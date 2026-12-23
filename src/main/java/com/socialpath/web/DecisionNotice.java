package com.socialpath.web;

import com.socialpath.security.SecurityUser;
import com.socialpath.service.DecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Whether the user menu leads to the administrators' decisions: most people have none. */
@Component
@RequiredArgsConstructor
public class DecisionNotice {

    private final DecisionService decisions;

    public boolean isNeeded() {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        return who != null && who.getPrincipal() instanceof SecurityUser viewer
                && decisions.anyAbout(viewer.getUsername());
    }
}
