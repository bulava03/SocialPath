package com.socialpath.admin.web;

import com.socialpath.admin.account.AccountService;
import com.socialpath.admin.account.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

/** The way in: with a password, or for the first time with a one-time code. */
@Controller
public class SignInController {

    private static final String LOGIN = "login";

    private final AccountService accounts;
    private final SessionService sessions;

    public SignInController(AccountService accounts, SessionService sessions) {
        this.accounts = accounts;
        this.sessions = sessions;
    }

    @GetMapping("/login")
    public String loginPage() {
        return LOGIN;
    }

    @PostMapping("/login")
    public String login(@RequestParam String login, @RequestParam String password, Model model,
                        HttpServletResponse response) {
        Optional<String> admin = accounts.check(login.strip(), password);
        if (admin.isEmpty()) {
            model.addAttribute(LOGIN, login);
            model.addAttribute("error", "The login or the password is wrong, or there were too many attempts. "
                    + "After five wrong passwords wait 15 minutes.");
            return LOGIN;
        }
        return enter(admin.get(), response);
    }

    @GetMapping("/activate")
    public String activationPage() {
        return "activate";
    }

    /**
     * Sets the first password, or a new one instead of a forgotten one.
     * @param login the login
     * @param code the one-time code
     * @param password the password
     * @param repeated the password again
     * @param model the model for showing the form again
     * @param response receives the session's cookie
     * @return the start page, or the form with an error
     */
    @PostMapping("/activate")
    public String activate(@RequestParam String login, @RequestParam String code, @RequestParam String password,
                           @RequestParam String repeated, Model model, HttpServletResponse response) {
        String error;
        try {
            if (!password.equals(repeated)) {
                throw new IllegalArgumentException("The passwords do not match.");
            }
            Optional<String> admin = accounts.choosePassword(login.strip(), code, password);
            if (admin.isPresent()) {
                return enter(admin.get(), response);
            }
            error = "The login or the code is wrong, or the code has expired.";
        } catch (IllegalArgumentException e) {
            error = e.getMessage();
        }
        model.addAttribute(LOGIN, login);
        model.addAttribute("code", code);
        model.addAttribute("error", error);
        return "activate";
    }

    private String enter(String login, HttpServletResponse response) {
        SessionCookie.write(response, sessions.open(login));
        return "redirect:/";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        SessionCookie.read(request).ifPresent(sessions::end);
        SessionCookie.clear(response);
        return "redirect:/login";
    }
}
