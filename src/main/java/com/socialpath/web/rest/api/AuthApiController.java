package com.socialpath.web.rest.api;

import com.socialpath.dto.api.LoginRequest;
import com.socialpath.dto.api.LoginResponse;
import com.socialpath.dto.api.UserSummary;
import com.socialpath.dto.response.ApiError;
import com.socialpath.entity.User;
import com.socialpath.entity.UserSession;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.exception.UserBannedException;
import com.socialpath.security.CredentialsCheck;
import com.socialpath.security.CurrentSession;
import com.socialpath.security.CurrentUser;
import com.socialpath.security.JwtTokenProvider;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Sign-in for clients other than the browser, such as the desktop app. They
 * receive the session token in the response body and send it back in the
 * Authorization header. The session is the same kind a browser gets, so it
 * is listed on the security page and can be ended there.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthApiController {

    private final CredentialsCheck credentials;
    private final SessionService sessionService;
    private final JwtTokenProvider jwtTokenProvider;

    /**
     * Signs in and opens a session.
     * @param body the login and password
     * @param request the sign-in request, for the address and client name
     * @return the session token and the account, or 401
     */
    @PostMapping("/login")
    public ResponseEntity<Object> login(@RequestBody LoginRequest body, HttpServletRequest request) {
        if (body.login() == null || body.password() == null) {
            throw new IllegalArgumentException("Login and password are required");
        }
        Optional<User> found = credentials.check(body.login(), body.password());
        if (found.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(CredentialsCheck.REFUSED));
        }
        User user = found.get();
        if (CredentialsCheck.needsPhoneConfirmation(user)) {
            throw new ForbiddenOperationException("Confirm your phone number on the website first");
        }
        if (!SecurityUser.fromUser(user).isEnabled()) {
            throw new UserBannedException("Account is banned");
        }
        UserSession session = sessionService.open(user.getLogin(), request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new LoginResponse(jwtTokenProvider.createToken(session), UserSummary.from(user)));
    }

    /**
     * Tells who is signed in, to check a saved token when the client starts.
     * @param me the signed-in user
     * @return the account
     */
    @GetMapping("/me")
    public UserSummary me(@CurrentUser User me) {
        return UserSummary.from(me);
    }

    /**
     * Ends the session, so its token stops working.
     * @param sessionId the session the request was made with
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestAttribute(CurrentSession.ATTRIBUTE) String sessionId) {
        sessionService.end(sessionId);
    }
}
