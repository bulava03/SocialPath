package com.socialpath;

import com.socialpath.config.SecurityConfig;
import com.socialpath.dto.response.FeedPage;
import com.socialpath.dto.response.PublicationPresentable;
import com.socialpath.dto.response.RepliesPage;
import com.socialpath.entity.Publication;
import com.socialpath.entity.User;
import com.socialpath.entity.UserSession;
import com.socialpath.exception.RestExceptionHandler;
import com.socialpath.security.AuthCookie;
import com.socialpath.security.CredentialsCheck;
import com.socialpath.security.JwtAuthenticationEntryPoint;
import com.socialpath.security.JwtTokenFilter;
import com.socialpath.security.JwtTokenProvider;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.CommentsService;
import com.socialpath.service.SessionService;
import com.socialpath.service.UserService;
import com.socialpath.web.rest.api.AuthApiController;
import com.socialpath.web.rest.api.FeedApiController;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotatedBeanDefinitionReader;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The JSON API as a client sees it: requests pass the real security chain,
 * only the services and the database behind them are mocked.
 */
class ApiTest {

    private static final String SECRET = "test-secret-key-0123456789abcdef0123456789abcdef";

    private UserService userService;
    private SessionService sessionService;
    private CommentsService commentsService;
    private JwtTokenProvider tokens;
    private GenericWebApplicationContext context;
    private MockMvc mvc;
    private User anna;
    private UserSession session;

    @EnableWebMvc
    static class WebConfig {
    }

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        sessionService = mock(SessionService.class);
        commentsService = mock(CommentsService.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        UserDetailsService users = mock(UserDetailsService.class);
        tokens = new JwtTokenProvider(users, SECRET, "token");

        anna = user("anna");
        LocalDateTime now = LocalDateTime.now();
        session = new UserSession("anna", "127.0.0.1", null, null, now, now.plusDays(7));
        when(passwordEncoder.matches("right", "hash")).thenReturn(true);
        when(users.loadUserByUsername("anna")).thenReturn(SecurityUser.fromUser(anna));
        when(sessionService.open("anna", "127.0.0.1", "SocialPathDesktop/1.0")).thenReturn(session);
        when(sessionService.findActive(session.getId(), "anna")).thenReturn(Optional.of(session));

        context = new GenericWebApplicationContext(new MockServletContext());
        context.registerBean(UserService.class, () -> userService);
        context.registerBean(SessionService.class, () -> sessionService);
        context.registerBean(CommentsService.class, () -> commentsService);
        context.registerBean(PasswordEncoder.class, () -> passwordEncoder);
        context.registerBean(JwtTokenProvider.class, () -> tokens);
        context.registerBean(AuthCookie.class, () -> new AuthCookie(tokens, "token"));
        new AnnotatedBeanDefinitionReader(context).register(WebConfig.class, SecurityConfig.class, JwtTokenFilter.class,
                JwtAuthenticationEntryPoint.class, CredentialsCheck.class, RestExceptionHandler.class,
                AuthApiController.class, FeedApiController.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @AfterEach
    void close() {
        context.close();
    }

    private User user(String login) {
        User user = new User();
        user.setLogin(login);
        user.setPassword("hash");
        user.setFirstName("Anna");
        user.setLastName("Smith");
        user.setEmail("anna@example.com");
        when(userService.findByLogin(login)).thenReturn(user);
        return user;
    }

    private static MockHttpServletRequestBuilder login(String body) {
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)
                .header(HttpHeaders.USER_AGENT, "SocialPathDesktop/1.0");
    }

    private static String credentials(String login, String password) {
        return "{\"login\":\"" + login + "\",\"password\":\"" + password + "\"}";
    }

    private MockHttpServletRequestBuilder signedIn(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.createToken(session));
    }

    private static PublicationPresentable publication(long id, List<PublicationPresentable> replies) {
        return new PublicationPresentable(id, "anna", "Anna Smith", null, "Text " + id,
                LocalDateTime.of(2026, 1, 2, 3, 4), List.of(), false, null, replies, 3, 3, null);
    }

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

        for (String login : List.of("pending", "older", "banned")) {
            mvc.perform(login(credentials(login, "right")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").isNotEmpty());
        }
        verify(sessionService, never()).open(any(), any(), any());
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
