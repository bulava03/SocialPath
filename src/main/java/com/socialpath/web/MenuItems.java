package com.socialpath.web;

import com.socialpath.security.SecurityUser;
import com.socialpath.service.DecisionService;
import com.socialpath.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.function.Predicate;

/** Items of the user menu that most people never need, shown only to those who do. */
@Component
@RequiredArgsConstructor
public class MenuItems {

    private final DecisionService decisions;
    private final ReportService reports;

    public boolean isDecisions() {
        return viewer(decisions::anyAbout);
    }

    public boolean isReports() {
        return viewer(reports::anyOf);
    }

    private static boolean viewer(Predicate<String> has) {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        return who != null && who.getPrincipal() instanceof SecurityUser viewer && has.test(viewer.getUsername());
    }
}
