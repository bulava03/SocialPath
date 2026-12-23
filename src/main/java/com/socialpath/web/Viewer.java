package com.socialpath.web;

import com.socialpath.security.SecurityUser;
import com.socialpath.service.ModerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** What the pages show only to administrators of the site. */
@Component
@RequiredArgsConstructor
public class Viewer {

    private final ModerationService moderation;

    /**
     * Whether the page is opened by an administrator.
     * @return true for a signed-in administrator
     */
    public boolean isAdmin() {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        return who != null && who.getPrincipal() instanceof SecurityUser viewer && viewer.isAdmin();
    }

    /**
     * How many tasks wait for this administrator.
     * @return the number, 0 for everyone else
     */
    public long getTasks() {
        return isAdmin()
                ? moderation.countOpenTasks(SecurityContextHolder.getContext().getAuthentication().getName()) : 0;
    }
}
