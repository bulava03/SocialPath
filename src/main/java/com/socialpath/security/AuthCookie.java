package com.socialpath.security;

import com.socialpath.entity.UserSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

/**
 * The cookie that carries the session token. Its flags are the security:
 * HttpOnly keeps scripts from reading it, SameSite=Strict is the CSRF
 * protection (the CSRF filter is off, see SecurityConfig), Secure keeps it
 * off plain HTTP.
 */
@Component
public class AuthCookie {

    /** The cookie of a user with a blocked account: it opens the decisions about them, and nothing else. */
    public static final String APPEALS = "appeals";

    /** Stands where a session's token has the session, so it is no session's token. */
    private static final String APPEALS_ONLY = "appeals-only";
    private static final Duration APPEALS_TIME = Duration.ofMinutes(30);

    private final JwtTokenProvider jwtTokenProvider;
    private final String name;

    public AuthCookie(JwtTokenProvider jwtTokenProvider, @Value("${jwt.cookie-name}") String name) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.name = name;
    }

    /**
     * A Set-Cookie value with a fresh token for the session; token and cookie
     * both last until the session's current expiry.
     * @param session the session to sign in with
     * @return the header value
     */
    public String issue(UserSession session) {
        Instant expiresAt = session.getExpiresAt().atZone(ZoneId.systemDefault()).toInstant();
        return build(jwtTokenProvider.createToken(session), Duration.between(Instant.now(), expiresAt));
    }

    /**
     * A Set-Cookie value that deletes the cookie.
     * @return the header value
     */
    public String clear() {
        return build("", Duration.ZERO);
    }

    /**
     * A Set-Cookie value that lets a user with a blocked account appeal.
     * @param login the user, whose password has been checked
     * @return the header value
     */
    public String issueForAppeals(String login) {
        return build(APPEALS, appealPass(login), APPEALS_TIME, "/decisions");
    }

    /**
     * The same pass for a client without cookies.
     * @param login the user, whose password has been checked
     * @return the pass, which opens the decisions about the user and nothing else
     */
    public String appealPass(String login) {
        return jwtTokenProvider.createToken(login, APPEALS_ONLY, Instant.now().plus(APPEALS_TIME));
    }

    /**
     * Who may appeal with a cookie.
     * @param value the cookie's value, or null
     * @return the login, or empty when the cookie is missing, expired or something else
     */
    public Optional<String> appealing(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            JwtTokenProvider.TokenClaims claims = jwtTokenProvider.parse(value);
            return APPEALS_ONLY.equals(claims.sessionId()) ? Optional.of(claims.login()) : Optional.empty();
        } catch (JwtAuthenticationException e) {
            return Optional.empty();
        }
    }

    private String build(String value, Duration maxAge) {
        return build(name, value, maxAge, "/");
    }

    private static String build(String name, String value, Duration maxAge, String path) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(path)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
