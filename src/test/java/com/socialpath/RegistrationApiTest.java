package com.socialpath;

import com.socialpath.dto.request.RegistrationForm;
import com.socialpath.entity.Country;
import com.socialpath.entity.PhoneCode;
import com.socialpath.entity.User;
import com.socialpath.service.PhoneVerificationService.Outcome;
import com.socialpath.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Signing up through the API, with nobody signed in. */
class RegistrationApiTest extends ApiTestSupport {

    private static final String FORM = "{\"login\":\"newbie\",\"firstName\":\"New\"}";

    private final PhoneCode code = new PhoneCode("anna");

    @BeforeEach
    void sendCode() {
        code.setPhone("+12015550123");
        anna.setPhone("+12015550123");
        anna.setPhoneVerified(false);
        when(phoneVerification.requestCode(any(User.class))).thenReturn(code);
        when(phoneVerification.find("code")).thenReturn(Optional.of(code));
        when(userService.validateRegistration(any())).thenReturn(ValidationResult.success());
    }

    private static String typed(String digits) {
        return "{\"code\":\"" + digits + "\"}";
    }

    @Test
    void reference_ListsWhatTheFormsOffer() throws Exception {
        when(countryService.findAll()).thenReturn(List.<Country>of());

        mvc.perform(get("/api/reference"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupCategories[0].label").exists())
                .andExpect(jsonPath("$.contactVisibilities.length()").value(3));
    }

    @Test
    void register_CreatesAPendingAccountAndTellsWhereTheCodeWent() throws Exception {
        anna.setPendingSince(LocalDateTime.now());

        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON).content(FORM))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").value("+1 201-555-0123"))
                .andExpect(jsonPath("$.newAccount").value(true))
                .andExpect(jsonPath("$.demoInbox").exists());

        verify(userService).addUser(argThat(user -> user.getPendingSince() != null));
    }

    @Test
    void register_Refused_TellsWhy() throws Exception {
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(FORM.replace("newbie", "anna")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("This login is already taken."));

        when(userService.validateRegistration(any(RegistrationForm.class)))
                .thenReturn(ValidationResult.failure("Email is required"));
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON).content(FORM))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Email is required"));
        verify(userService, never()).addUser(any());
    }

    @Test
    void rightCode_SignsInAndSendsTheEmailLink() throws Exception {
        anna.setPendingSince(LocalDateTime.now());
        when(phoneVerification.confirm(code, "123456")).thenReturn(Outcome.CONFIRMED);

        mvc.perform(post("/api/registrations/code/confirm").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.USER_AGENT, "SocialPathDesktop/1.0").content(typed("123456")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.login").value("anna"));
        verify(emailVerification).sendLink(anna, "http://localhost");
    }

    @Test
    void wrongCode_DoesNotSignIn() throws Exception {
        when(phoneVerification.confirm(code, "000000")).thenReturn(Outcome.WRONG_CODE);

        mvc.perform(post("/api/registrations/code/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content(typed("000000")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
        verify(sessionService, never()).open(any(), any(), any());
    }

    @Test
    void codeForANewNumberOfAConfirmedAccount_IsNotAWayIn() throws Exception {
        anna.setPhoneVerified(true);

        mvc.perform(post("/api/registrations/code/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content(typed("123456")))
                .andExpect(status().isNotFound());
        verify(phoneVerification, never()).confirm(any(), any());
    }

    @Test
    void resend_OnlyAfterThePause() throws Exception {
        mvc.perform(post("/api/registrations/code/resend")).andExpect(status().isOk());
        verify(phoneVerification).requestCode(anna);

        when(phoneVerification.secondsUntilResend(code)).thenReturn(40L);
        mvc.perform(post("/api/registrations/code/resend"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("You can ask for a new code in 40 s."));
    }

    @Test
    void cancel_ForgetsTheRegistration() throws Exception {
        mvc.perform(delete("/api/registrations/code")).andExpect(status().isNoContent());
        verify(phoneVerification).cancelRegistration(code);

        mvc.perform(delete("/api/registrations/unknown")).andExpect(status().isNoContent());
    }

    @Test
    void login_WithAnUnconfirmedNumber_LeadsToTheCode() throws Exception {
        mvc.perform(login(credentials("anna", "right")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.confirmation.phone").value("+1 201-555-0123"))
                .andExpect(jsonPath("$.confirmation.newAccount").value(false))
                .andExpect(jsonPath("$.token").doesNotExist());
    }
}
