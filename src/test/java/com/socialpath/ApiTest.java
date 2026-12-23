package com.socialpath;

import com.socialpath.dto.response.FeedPage;
import com.socialpath.dto.response.PublicationPresentable;
import com.socialpath.dto.response.RepliesPage;
import com.socialpath.dto.response.DecisionView;
import com.socialpath.dto.response.ReportView;
import com.socialpath.entity.PhoneCode;
import com.socialpath.entity.Publication;
import com.socialpath.entity.User;
import com.socialpath.security.JwtTokenFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import org.springframework.http.MediaType;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sign-in and reading feeds through the API. */
class ApiTest extends ApiTestSupport {

    @Test
    void login_RightPassword_ReturnsAWorkingTokenAndNoCookie() throws Exception {
        String body = mvc.perform(login(credentials("anna", "right")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.user.login").value("anna"))
                .andExpect(jsonPath("$.user.firstName").value("Anna"))
                .andExpect(content().string(not(containsString("hash"))))
                .andExpect(content().string(not(containsString("anna@example.com"))))
                .andReturn().getResponse().getContentAsString();

        String token = com.jayway.jsonpath.JsonPath.read(body, "$.token");
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("anna"));
    }

    @Test
    void login_WrongPasswordAndUnknownUser_GetTheSameAnswer() throws Exception {
        for (String body : List.of(credentials("anna", "wrong"), credentials("nobody", "right"))) {
            mvc.perform(login(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Incorrect login or password"));
        }
        verify(sessionService, never()).open(any(), any(), any());
    }

    @Test
    void login_PhoneNotConfirmedOrBanned_IsRefusedWithoutASession() throws Exception {
        user("pending").setPendingSince(LocalDateTime.now());
        user("older").setPhone("+12015550177");
        user("banned").setBan(LocalDateTime.now().plusDays(1));

        PhoneCode code = new PhoneCode("older");
        code.setPhone("+12015550177");
        when(phoneVerification.requestCode(any(User.class))).thenReturn(code);

        for (String login : List.of("pending", "older", "banned")) {
            mvc.perform(login(credentials(login, "right")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").isNotEmpty());
        }
        verify(sessionService, never()).open(any(), any(), any());
    }

    @Test
    void aBlockedUser_GetsAPass_ForTheDecisionsAlone() throws Exception {
        user("banned").setBan(LocalDateTime.of(9999, 12, 31, 0, 0));
        String answer = mvc.perform(login(credentials("banned", "right"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("This account is blocked."))
                .andReturn().getResponse().getContentAsString();
        String pass = "Bearer " + answer.replaceAll(".*\"appealPass\":\"([^\"]+)\".*", "$1");
        when(decisions.about("banned")).thenReturn(List.of(new DecisionView(3, "Your account is blocked", "Spam", null,
                LocalDateTime.of(2026, 1, 2, 3, 4), null, false, null, null, false)));

        mvc.perform(get("/api/decisions").header(HttpHeaders.AUTHORIZATION, pass)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Your account is blocked"))
                .andExpect(jsonPath("$[0].madeAt").value("2026-01-02T03:04:00Z"));
        mvc.perform(post("/api/decisions/3/appeal").header(HttpHeaders.AUTHORIZATION, pass)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Mistake\"}")).andExpect(status().isNoContent());
        verify(decisions).appeal("banned", 3, "Mistake");

        for (String closed : List.of("/api/auth/me", "/api/me/reports", "/api/me/moderation", "/api/me/profile")) {
            mvc.perform(get(closed).header(HttpHeaders.AUTHORIZATION, pass)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/api/decisions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/decisions").header(HttpHeaders.AUTHORIZATION, "Bearer forged"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void decisionsAndReports_OfTheSignedInUser() throws Exception {
        when(reports.anyOf("anna")).thenReturn(true);
        when(reports.of("anna")).thenReturn(List.of(new ReportView(true, "bob", "Bob", "Text", "Spam", null,
                LocalDateTime.of(2026, 1, 2, 3, 4), "Being considered", null)));
        mvc.perform(signedIn(get("/api/me/moderation"))).andExpect(jsonPath("$.reports").value(true))
                .andExpect(jsonPath("$.decisions").value(false));
        mvc.perform(signedIn(get("/api/me/reports"))).andExpect(jsonPath("$[0].state").value("Being considered"));
        mvc.perform(signedIn(get("/api/decisions"))).andExpect(status().isOk());
    }

    @Test
    void login_MissingFieldsOrBrokenJson_BadRequest() throws Exception {
        for (String body : List.of("{}", "{\"login\":\"anna\"}", "{oops")) {
            mvc.perform(login(body)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isNotEmpty());
        }
    }

    @Test
    void withoutAToken_JsonUnauthorizedInsteadOfARedirect() throws Exception {
        for (String path : List.of("/api/auth/me", "/api/users/anna/posts", "/api/posts/1/replies")) {
            mvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Unauthorized"));
        }
    }

    @Test
    void endedSession_ItsTokenStopsWorking() throws Exception {
        when(sessionService.findActive(session.getId(), "anna")).thenReturn(Optional.empty());

        mvc.perform(signedIn(get("/api/auth/me"))).andExpect(status().isUnauthorized());
    }

    @Test
    void extendedSession_SendsAFreshTokenInAHeaderNotACookie() throws Exception {
        when(sessionService.touch(session, "127.0.0.1")).thenReturn(true);

        String fresh = mvc.perform(signedIn(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn().getResponse().getHeader(JwtTokenFilter.REFRESHED_TOKEN);

        assertEquals(session.getId(), tokens.parse(fresh).sessionId());
    }

    @Test
    void logout_EndsTheSession() throws Exception {
        mvc.perform(signedIn(post("/api/auth/logout"))).andExpect(status().isNoContent());

        verify(sessionService).end(session.getId());
    }

    @Test
    void userPosts_ReturnsThePortionWithRepliesAndWhereToContinue() throws Exception {
        PublicationPresentable reply = publication(8, List.of());
        when(commentsService.loadUserFeed("anna", 20L))
                .thenReturn(new FeedPage(List.of(publication(7, List.of(reply))), 7L));

        String created = LocalDateTime.of(2026, 1, 2, 3, 4).atZone(ZoneId.systemDefault()).toInstant().toString();
        mvc.perform(signedIn(get("/api/users/anna/posts?before=20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextBefore").value(7))
                .andExpect(jsonPath("$.items[0].id").value(7))
                .andExpect(jsonPath("$.items[0].author.name").value("Anna Smith"))
                .andExpect(jsonPath("$.items[0].createdAt").value(created))
                .andExpect(jsonPath("$.items[0].hiddenReplies").value(3))
                .andExpect(jsonPath("$.items[0].replies[0].id").value(8));
    }

    @Test
    void userPosts_UnknownOrUnconfirmedUser_NotFound() throws Exception {
        user("pending").setPendingSince(LocalDateTime.now());

        for (String login : List.of("nobody", "pending")) {
            mvc.perform(signedIn(get("/api/users/" + login + "/posts")))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("User not found"));
        }
    }

    @Test
    void userPosts_BeforeIsNotANumber_BadRequest() throws Exception {
        mvc.perform(signedIn(get("/api/users/anna/posts?before=abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Malformed request"));
    }

    @Test
    void replies_LastPortion_HasNothingToContinueWith() throws Exception {
        when(commentsService.findById(7L)).thenReturn(new Publication());
        when(commentsService.loadReplies(7L, null))
                .thenReturn(new RepliesPage(List.of(publication(8, List.of())), null, 0, 0));

        mvc.perform(signedIn(get("/api/posts/7/replies")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(8))
                .andExpect(jsonPath("$.nextBefore").value(nullValue()));
    }

    @Test
    void replies_UnknownPost_NotFound() throws Exception {
        mvc.perform(signedIn(get("/api/posts/99/replies"))).andExpect(status().isNotFound());
    }
}
