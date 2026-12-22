package com.socialpath.web;

import com.socialpath.entity.UserTheme;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.ThemeService;
import com.socialpath.theme.Palette;
import com.socialpath.theme.Theme;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The styles every page adds for the viewer's theme (shared/theme.html), the
 * error page included. Classic adds none: its colors are those of layout.css.
 */
@Component
@RequiredArgsConstructor
public class PageTheme {

    private final ThemeService themeService;

    /**
     * A rule for the page.
     * @param css the rule
     * @param media when it applies: always, or only on a device set to dark
     */
    public record Style(String css, String media) {
    }

    /**
     * The styles for whoever the request is from.
     * @return the rule, or null for Classic and for a visitor who is not signed in
     */
    public Style current() {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        if (who == null || !(who.getPrincipal() instanceof SecurityUser viewer)) {
            return null;
        }
        return of(themeService.of(viewer.getUsername()));
    }

    static Style of(UserTheme mine) {
        if (mine.isFollowDevice()) {
            return new Style(rule(Palette.of(Theme.DARK.getLook())), "(prefers-color-scheme: dark)");
        }
        return mine.getTheme() == Theme.CLASSIC ? null
                : new Style(rule(Palette.of(mine.lookOf(mine.getTheme()))), "all");
    }

    private static String rule(Palette palette) {
        return ":root{" + palette.getCss() + "}";
    }
}
