package com.socialpath;

import com.socialpath.dto.request.UserUpdate;
import com.socialpath.dto.response.SessionView;
import com.socialpath.entity.PhoneCode;
import com.socialpath.exception.InvalidImageException;
import com.socialpath.service.PhoneVerificationService.Outcome;
import com.socialpath.validation.PhoneNumbers;
import com.socialpath.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The signed-in user's account through the API. */
class AccountApiTest extends ApiTestSupport {

    private final PhoneCode code = new PhoneCode("anna");

    @BeforeEach
    void confirmContacts() throws Exception {
        anna.setPhone("+12015550123");
        anna.setPhoneVerified(true);
        anna.setEmailVerified(true);
        code.setPhone("+12015550199");
        when(userService.validateUserUpdate(any())).thenAnswer(call -> {
            PhoneNumbers.resolve(call.getArgument(0));
            return ValidationResult.success();
        });
        when(avatars.updateAvatar(any(), any(), any())).thenAnswer(call -> call.getArgument(0));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(signedIn(post(path)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions saveProfile(String email, String number) throws Exception {
        return mvc.perform(signedIn(post("/api/me/profile")).param("login", "bob").param("firstName", "Anna")
                .param("email", email).param("phoneRegion", "US").param("phoneNumber", number));
    }

    @Test
    void profile_HasTheNamesItIsSavedWith() throws Exception {
        mvc.perform(signedIn(get("/api/me/profile")))
                .andExpect(jsonPath("$.phoneRegion").value("US"))
                .andExpect(jsonPath("$.email").value(anna.getEmail()))
                .andExpect(jsonPath("$.phoneConfirmed").value(true));
    }

    @Test
    void saveProfile_TheSameContacts_NothingToConfirm() throws Exception {
        saveProfile(anna.getEmail(), "2015550123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneCodeSent").value(false))
                .andExpect(jsonPath("$.emailLinkSent").value(false));
        // The login in the form is not whose profile is saved.
        verify(userService).updateUser(argThat((UserUpdate update) -> "anna".equals(update.getLogin())));
    }

    @Test
    void saveProfile_NewContacts_SendsTheCodeAndTheLink() throws Exception {
        saveProfile("new@example.com", "2015550199")
                .andExpect(jsonPath("$.phoneCodeSent").value(true))
                .andExpect(jsonPath("$.emailLinkSent").value(true));
        verify(phoneVerification).requestCode(anna, "+12015550199");
        verify(emailVerification).sendLink(eq(anna), any());
    }

    @Test
    void saveProfile_Refused_TellsWhy() throws Exception {
        when(avatars.updateAvatar(any(), any(), any())).thenThrow(new InvalidImageException("Not a picture"));
        mvc.perform(signedIn(multipart("/api/me/profile").file(new MockMultipartFile("file", new byte[] {1})))
                        .param("email", "a@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Not a picture"));

        doReturn(ValidationResult.failure("First name is required")).when(userService).validateUserUpdate(any());
        saveProfile("a@example.com", "2015550123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("First name is required"));
        verify(userService, never()).updateUser(any());
    }

    @Test
    void changePassword_ChecksTheOldOneAndEndsOtherSessions() throws Exception {
        String form = "{\"oldPassword\":\"%s\",\"password\":\"new-secret\",\"confirmPassword\":\"%s\"}";

        send("/api/me/password", form.formatted("wrong-pass", "new-secret")).andExpect(status().isBadRequest());
        send("/api/me/password", form.formatted("right", "other")).andExpect(status().isBadRequest());
        send("/api/me/password", "{}").andExpect(status().isBadRequest());
        verify(userService, never()).updatePassword(any(), any());

        send("/api/me/password", form.formatted("right", "new-secret")).andExpect(status().isNoContent());
        verify(userService).updatePassword("anna", "new-secret");
        verify(sessionService).endOthers("anna", session.getId());
    }

    @Test
    void sessions_AreListedAndEnded() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        when(sessionService.list("anna", session.getId())).thenReturn(
                List.of(new SessionView("s1", "Chrome", "Windows", "127.0.0.1", null, now, now, true)));

        mvc.perform(signedIn(get("/api/me/sessions")))
                .andExpect(jsonPath("$[0].browser").value("Chrome"))
                .andExpect(jsonPath("$[0].current").value(true));
        mvc.perform(signedIn(delete("/api/me/sessions/s2"))).andExpect(status().isNoContent());
        verify(sessionService).end("anna", "s2");
        mvc.perform(signedIn(delete("/api/me/sessions"))).andExpect(status().isNoContent());
        verify(sessionService).endOthers("anna", session.getId());
    }

    @Test
    void contacts_TellWhatIsWaiting() throws Exception {
        when(phoneVerification.findWaiting("anna")).thenReturn(Optional.of(code));
        mvc.perform(signedIn(get("/api/me/contacts")))
                .andExpect(jsonPath("$.phone").value("+1 201-555-0123"))
                .andExpect(jsonPath("$.pendingPhone").value("+1 201-555-0199"));

        // A code for the number that is already confirmed has nothing left to do.
        code.setPhone(anna.getPhone());
        mvc.perform(signedIn(get("/api/me/contacts"))).andExpect(jsonPath("$.pendingPhone").isEmpty());
    }

    @Test
    void phoneCode_IsSentAndConfirmed() throws Exception {
        send("/api/me/phone/code", "").andExpect(status().isBadRequest());
        send("/api/me/phone/confirm", "{\"code\":\"123456\"}").andExpect(status().isBadRequest());

        when(phoneVerification.findWaiting("anna")).thenReturn(Optional.of(code));
        send("/api/me/phone/code", "").andExpect(status().isNoContent());
        verify(phoneVerification).requestCode(anna, "+12015550199");

        when(phoneVerification.confirm(code, "000000")).thenReturn(Outcome.WRONG_CODE);
        when(phoneVerification.confirm(code, "123456")).thenReturn(Outcome.CONFIRMED);
        send("/api/me/phone/confirm", "{\"code\":\"000000\"}").andExpect(status().isBadRequest());
        send("/api/me/phone/confirm", "{\"code\":\"123456\"}").andExpect(status().isNoContent());

        when(phoneVerification.secondsUntilResend(code)).thenReturn(30L);
        send("/api/me/phone/code", "").andExpect(status().isBadRequest());
    }

    @Test
    void emailLink_IsSentWhileUnconfirmed() throws Exception {
        send("/api/me/email/link", "").andExpect(status().isBadRequest());

        anna.setEmailVerified(false);
        send("/api/me/email/link", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The letter could not be sent. Try again later."));
        when(emailVerification.sendLink(eq(anna), any())).thenReturn(true);
        send("/api/me/email/link", "").andExpect(status().isNoContent());
    }
}
