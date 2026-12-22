package com.socialpath.desktop.ui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import com.socialpath.desktop.model.Themes;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.image.Image;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;

/** Paints the window in a theme: a small stylesheet over app.css replaces its colors and corners. */
class ThemePainter {

    /** The corners app.css has. */
    private static final int USUAL_RADIUS = 16;

    private final Parent window;
    private final Backdrop backdrop;
    private Themes.Palette shown;

    ThemePainter(Parent window, Backdrop backdrop) {
        this.window = window;
        this.backdrop = backdrop;
    }

    /**
     * Paints the window.
     * @param palette the theme, or null for Classic
     * @param photo the photo behind the panels, or null for the program's picture
     */
    void show(Themes.Palette palette, Image photo) {
        boolean dark = palette != null && palette.dark();
        if (dark != (shown != null && shown.dark())) {
            // Menus, lists and scroll bars come from the base theme.
            Application.setUserAgentStylesheet((dark ? new PrimerDark() : new PrimerLight()).getUserAgentStylesheet());
        }
        shown = palette;
        window.getStylesheets().setAll(palette == null ? new String[0] : new String[] {address(css(palette))});
        backdrop.show(palette, photo);
    }

    /**
     * Shows a photo that took a moment to load, unless the theme has changed since.
     * @param palette the theme it is for
     * @param photo the photo
     */
    void showPhoto(Themes.Palette palette, Image photo) {
        if (shown == palette) {
            backdrop.show(palette, photo);
        }
    }

    private static String address(String css) {
        return "data:text/css;base64," + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }

    static String css(Themes.Palette palette) {
        return ".root{" + colors(palette.colors()) + "}" + (palette.radius() == USUAL_RADIUS ? ""
                : corners(palette.radius()));
    }

    /**
     * The colors as app.css names them.
     * @param colors the colors by name
     * @return declarations for a rule or a style
     */
    static String colors(Map<String, String> colors) {
        return colors.entrySet().stream().map(color -> "-sp-" + color.getKey() + ":" + color.getValue() + ";")
                .collect(Collectors.joining());
    }

    private static String corners(int radius) {
        long small = Math.round(radius * 0.62);
        int pill = radius < 6 ? 4 : 21;
        return rule(".surface,.form-card,.page-header,.empty-note", radius)
                + rule(".text-field,.option-box,.text-area,.button.soft,.button.nav,.button.action,.button.undo,"
                + ".composer.reply,.session-row,.form-message,.theme-device,.button.theme-option", small)
                + rule(".button.primary,.button.primary:focused,.search-bar .text-field", pill);
    }

    private static String rule(String selector, long radius) {
        return selector + "{-fx-background-radius:" + radius + "px;-fx-border-radius:" + radius + "px;}";
    }
}
