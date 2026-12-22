package com.socialpath.web;

import com.socialpath.entity.PhoneCode;
import com.socialpath.entity.User;
import com.socialpath.security.AuthCookie;
import com.socialpath.security.CredentialsCheck;
import com.socialpath.security.CurrentSession;
import com.socialpath.security.SignIn;
import com.socialpath.service.PhoneVerificationService;
import com.socialpath.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Login/logout, both submitted by plain HTML forms. The JWT never reaches
 * front-end JavaScript: it is set here as an HttpOnly, SameSite=Strict cookie
 * and cleared the same way. SameSite=Strict is also what protects the
 * cookie-based session against CSRF, which is why the Spring CSRF filter
 * stays disabled in SecurityConfig.
 *
 * <p>The login field also takes a confirmed phone number in the
 * international format (+ and the country code) or a confirmed email
 * address, with the same password.
 */
@Controller
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final CredentialsCheck credentials;
    private final SessionService sessionService;
    private final AuthCookie authCookie;
    private final SignIn signIn;
    private final PhoneVerificationService phoneVerification;

    /**
     * Authenticates by login or phone number, and password. On success opens
     * a session, sets the auth cookie and opens the user's page; otherwise
     * shows the login form again with an error and what was typed.
     * @param login the login, a phone number starting with +, or an email address
     * @param password the password from the form
     * @param model the model for re-rendering the form
     * @param httpRequest the sign-in request, for the address and browser
     * @param response receives the auth cookie
     * @return a redirect to the user's page or the phone confirmation, or the login page
     */
    @PostMapping("/login")
    public String login(@RequestParam String login, @RequestParam String password, Model model,
                        HttpServletRequest httpRequest, HttpServletResponse response) {
        User user = credentials.check(login, password).orElse(null);

        if (user == null) {
            model.addAttribute("login", login);
            model.addAttribute("errorText", CredentialsCheck.REFUSED);
            return "home/index";
        }
        if (CredentialsCheck.needsPhoneConfirmation(user)) {
            // A registration still waiting for its phone code, or an account
            // from before numbers were confirmed: the number is confirmed
            // first. A code is sent (or the recent one kept).
            PhoneCode code = phoneVerification.requestCode(user);
            return "redirect:/registration/confirm?id=" + code.getId();
        }
        return signIn.complete(user.getLogin(), httpRequest, response);
    }

    /**
     * Logs out: ends the session, so its token stops working even if a copy
     * of it is still around, and expires the auth cookie.
     * @param sessionId the session the request was made with
     * @param response receives the expired cookie
     * @return a redirect to the start page
     */
    @PostMapping("/logout")
    public String logout(@RequestAttribute(name = CurrentSession.ATTRIBUTE, required = false) String sessionId,
                         HttpServletResponse response) {
        sessionService.end(sessionId);
        response.addHeader(HttpHeaders.SET_COOKIE, authCookie.clear());
        return "redirect:/";
    }
}
