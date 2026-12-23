package com.socialpath.admin.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * The cookie with the session's token. The browser forgets it when it is
 * closed, never shows it to scripts, and sends it to this host only.
 */
public final class SessionCookie {

    /** Its name; the prefix makes the browser insist on Secure and on this very host. */
    public static final String NAME = "__Host-admin";

    private SessionCookie() {
    }

    public static Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        return cookies == null ? Optional.empty() : Arrays.stream(cookies)
                .filter(cookie -> NAME.equals(cookie.getName())).map(Cookie::getValue).findFirst();
    }

    static void write(HttpServletResponse response, String token) {
        add(response, ResponseCookie.from(NAME, token));
    }

    static void clear(HttpServletResponse response) {
        add(response, ResponseCookie.from(NAME, "").maxAge(Duration.ZERO));
    }

    private static void add(HttpServletResponse response, ResponseCookie.ResponseCookieBuilder cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                cookie.path("/").secure(true).httpOnly(true).sameSite("Strict").build().toString());
    }
}
