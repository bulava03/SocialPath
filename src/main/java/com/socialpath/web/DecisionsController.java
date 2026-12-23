package com.socialpath.web;

import com.socialpath.entity.User;
import com.socialpath.security.AuthCookie;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.DecisionService;
import com.socialpath.service.HandleAvatarService;
import com.socialpath.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

/**
 * The administrators' decisions about the user, with appeals. A user with a
 * blocked account cannot sign in, but after giving the right password gets a
 * cookie that opens this page and nothing else ({@link AuthCookie}).
 */
@Controller
@RequestMapping("/decisions")
@RequiredArgsConstructor
public class DecisionsController {

    private static final String SIGN_IN = "redirect:/";

    private final DecisionService decisions;
    private final UserService userService;
    private final HandleAvatarService handleAvatarService;
    private final AuthCookie authCookie;

    @GetMapping
    public String page(@CookieValue(name = AuthCookie.APPEALS, required = false) String pass,
                       Model model) {
        User user = whose(pass);
        return user == null ? SIGN_IN : show(user, model);
    }

    /**
     * Sends an appeal.
     * @param pass the cookie of a blocked one, or null
     * @param id the decision
     * @param text the appeal
     * @param model the model for showing the page again with an error
     * @return the page
     */
    @PostMapping("/{id}/appeal")
    public String appeal(@CookieValue(name = AuthCookie.APPEALS, required = false) String pass,
                         @PathVariable long id, @RequestParam String text, Model model) {
        User user = whose(pass);
        if (user == null) {
            return SIGN_IN;
        }
        try {
            decisions.appeal(user.getLogin(), id, text);
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorText", e.getMessage());
            model.addAttribute("failedId", id);
            model.addAttribute("failedText", text);
            return show(user, model);
        }
        return "redirect:/decisions";
    }

    private static Optional<User> signedIn() {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        return who != null && who.getPrincipal() instanceof SecurityUser viewer
                ? Optional.of(viewer.getUser()) : Optional.empty();
    }

    private User whose(String pass) {
        return signedIn().or(() -> authCookie.appealing(pass).map(userService::findByLogin)).orElse(null);
    }

    private String show(User user, Model model) {
        model.addAttribute("signedIn", signedIn().isPresent());
        model.addAttribute("decisions", decisions.about(user.getLogin()));
        handleAvatarService.handleAvatar(user, model, false);
        return "user/decisions";
    }
}
