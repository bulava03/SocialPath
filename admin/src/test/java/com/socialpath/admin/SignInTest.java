package com.socialpath.admin;

import com.socialpath.admin.web.SessionCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The way in, with the real security chain and database. */
class SignInTest extends DatabaseTest {

    private static final String PASSWORD = "a long password";

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void appointAnna() {
        user("anna");
        appoint("anna", "ABCDEFGHJKLMNPQR");
    }

    private MockHttpServletResponse activate(String code, String password, String repeated) throws Exception {
        return mvc.perform(post("/activate").with(csrf()).param("login", "anna").param("code", code)
                .param("password", password).param("repeated", repeated)).andReturn().getResponse();
    }

    private Cookie signIn(String login, String password) throws Exception {
        return mvc.perform(post("/login").with(csrf()).param("login", login).param("password", password))
                .andReturn().getResponse().getCookie(SessionCookie.NAME);
    }

    private boolean isIn(Cookie session) throws Exception {
        return mvc.perform(get("/").cookie(session)).andReturn().getResponse().getStatus() == 200;
    }

    @Test
    void theFirstTime_WithTheCode_ThenWithThePassword() throws Exception {
        assertNull(signIn("anna", PASSWORD), "there is no password yet");

        MockHttpServletResponse first = activate("abcd-efgh-jklm-npqr", PASSWORD, PASSWORD);
        assertEquals("/", first.getRedirectedUrl());
        assertTrue(isIn(first.getCookie(SessionCookie.NAME)));
        String cookie = first.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(each -> each.startsWith(SessionCookie.NAME + "=")).findFirst().orElseThrow();
        for (String flag : new String[] {"HttpOnly", "Secure", "SameSite=Strict", "Path=/"}) {
            assertTrue(cookie.contains(flag), flag);
        }

        Cookie session = signIn("anna", PASSWORD);
        mvc.perform(get("/").cookie(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Tester anna")));
    }

    @Test
    void theCode_WorksOnce_AndForADay() throws Exception {
        activate("ABCDEFGHJKLMNPQR", PASSWORD, PASSWORD);
        assertNull(activate("ABCDEFGHJKLMNPQR", "another password", "another password").getRedirectedUrl());
        assertNotNull(signIn("anna", PASSWORD));

        appoint("anna", "SECONDSECONDSECO");
        clock.move(Duration.ofHours(25));
        assertNull(activate("SECONDSECONDSECO", PASSWORD, PASSWORD).getRedirectedUrl());
    }

    @Test
    void aBadPassword_DoesNotUseUpTheCode() throws Exception {
        assertTrue(activate("ABCDEFGHJKLMNPQR", "short", "short").getContentAsString().contains("at least 12"));
        assertTrue(activate("ABCDEFGHJKLMNPQR", PASSWORD, "something else").getContentAsString().contains("do not match"));
        assertTrue(activate("ABCDEFGHJKLMNPQR", "x".repeat(73), "x".repeat(73)).getContentAsString().contains("too long"));
        assertEquals("/", activate("ABCDEFGHJKLMNPQR", PASSWORD, PASSWORD).getRedirectedUrl());
    }

    @Test
    void thePasswordOfTheSite_AndUsersOfTheSite_AreNoWayIn() throws Exception {
        user("bob");
        assertNull(signIn("anna", "hash"));
        assertNull(signIn("bob", "hash"));
        assertNull(signIn("nobody", "hash"));
    }

    @Test
    void afterFiveWrongPasswords_TheRightOneWaits() throws Exception {
        activate("ABCDEFGHJKLMNPQR", PASSWORD, PASSWORD);
        for (int i = 0; i < 4; i++) {
            assertNull(signIn("anna", "wrong"));
        }
        assertNotNull(signIn("anna", PASSWORD), "the right one starts the count anew");
        for (int i = 0; i < 5; i++) {
            assertNull(signIn("anna", "wrong"));
        }
        assertNull(signIn("anna", PASSWORD));
        clock.move(Duration.ofMinutes(16));
        assertNotNull(signIn("anna", PASSWORD));
    }

    @Test
    void aRemovedAdministrator_IsOutAtOnce_AndNeedsANewCodeAfterReturning() throws Exception {
        Cookie session = activate("ABCDEFGHJKLMNPQR", PASSWORD, PASSWORD).getCookie(SessionCookie.NAME);
        remove("anna");
        assertFalse(isIn(session));
        assertNull(signIn("anna", PASSWORD));

        appoint("anna", "SECONDSECONDSECO");
        assertNull(signIn("anna", PASSWORD));
        Cookie again = activate("SECONDSECONDSECO", "a new long password", "a new long password")
                .getCookie(SessionCookie.NAME);
        assertTrue(isIn(again));
        assertFalse(isIn(session), "sessions from before the new password are over");
    }

    @Test
    void aSession_EndsWhenUnused_AfterTwelveHours_AndOnLogout() throws Exception {
        Cookie session = activate("ABCDEFGHJKLMNPQR", PASSWORD, PASSWORD).getCookie(SessionCookie.NAME);
        for (int minutes = 0; minutes < 12 * 60 - 25; minutes += 25) {
            assertTrue(isIn(session));
            clock.move(Duration.ofMinutes(25));
        }
        clock.move(Duration.ofMinutes(25));
        assertFalse(isIn(session), "in use, but too old");

        Cookie unused = signIn("anna", PASSWORD);
        clock.move(Duration.ofMinutes(31));
        assertFalse(isIn(unused));

        Cookie left = signIn("anna", PASSWORD);
        mvc.perform(post("/logout").with(csrf()).cookie(left)).andExpect(redirectedUrl("/login"));
        assertFalse(isIn(left));
    }

    @Test
    void withoutASession_EverythingLeadsToTheForm_AndFormsNeedTheirToken() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/anything")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(post("/login").param("login", "anna").param("password", PASSWORD)).andExpect(status().isForbidden());
    }
}
