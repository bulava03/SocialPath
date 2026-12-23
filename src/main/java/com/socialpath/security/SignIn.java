package com.socialpath.security;

import com.socialpath.entity.User;
import com.socialpath.entity.UserSession;
import com.socialpath.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * The last step of every way in - login, phone number, a just-confirmed
 * registration: opens a session for the browser and sets its auth cookie.
 */
@Component
@RequiredArgsConstructor
public class SignIn {

    /** Where a signed-in user lands. */
    public static final String HOME = "redirect:/user/authorisation";

    private final SessionService sessionService;
    private final AuthCookie authCookie;

    /**
     * Signs a user in whose identity has been checked.
     * @param user who signs in
     * @param request the sign-in request, for the address and browser
     * @param response receives the auth cookie
     * @return a redirect to the user's page, or for a blocked account to the
     *         decisions about it, where it can be appealed against
     */
    public String complete(User user, HttpServletRequest request, HttpServletResponse response) {
        if (user.isBlocked()) {
            response.addHeader(HttpHeaders.SET_COOKIE, authCookie.issueForAppeals(user.getLogin()));
            return "redirect:/decisions";
        }
        UserSession session = sessionService.open(user.getLogin(), request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT));
        response.addHeader(HttpHeaders.SET_COOKIE, authCookie.issue(session));
        return HOME;
    }
}
