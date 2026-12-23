package com.socialpath.web;

import com.socialpath.entity.User;
import com.socialpath.security.AuthCookie;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Who may see the decisions about them: a signed-in user, or a blocked one with a pass ({@link AuthCookie}). */
@Component
@RequiredArgsConstructor
public class DecisionReader {

    private final UserService userService;
    private final AuthCookie authCookie;

    public Optional<User> signedIn() {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        return who != null && who.getPrincipal() instanceof SecurityUser viewer
                ? Optional.of(viewer.getUser()) : Optional.empty();
    }

    /**
     * The user behind the request.
     * @param pass the pass of a blocked user, or null
     * @return the user, or empty when there is neither a session nor a valid pass
     */
    public Optional<User> find(String pass) {
        return signedIn().or(() -> authCookie.appealing(pass).map(userService::findByLogin));
    }
}
