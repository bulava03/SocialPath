package com.socialpath.desktop.model;

import java.util.List;
import java.util.Map;

/**
 * The user's theme and all there are to choose from. The colors come from
 * the server, so they are the same as on the site.
 * @param theme the id of the chosen one
 * @param followDevice show CLASSIC or DARK as the computer is set, instead of it
 * @param custom the settings of the user's own theme
 * @param themes every theme, the user's own included
 */
public record Themes(String theme, boolean followDevice, Custom custom, List<Choice> themes) {

    /** The id of the user's own theme. */
    public static final String CUSTOM = "CUSTOM";
    private static final String CLASSIC = "CLASSIC";
    private static final String DARK = "DARK";

    /**
     * The settings of the user's own theme.
     * @param dark its base: Dark or Classic
     * @param accent the main color
     * @param background PICTURE, COLOR or PHOTO
     * @param fill the color behind the panels, with COLOR
     * @param photoId the last uploaded photo, or null
     * @param panelOpacity how solid the panels are, in percent
     * @param cornerRadius how round the corners are, in pixels
     */
    public record Custom(boolean dark, String accent, String background, String fill, String photoId,
                         int panelOpacity, int cornerRadius) {
    }

    /**
     * A theme to choose.
     * @param id what to send to choose it
     * @param label its name
     * @param palette its colors
     */
    public record Choice(String id, String label, Palette palette) {
    }

    /**
     * A theme's colors.
     * @param dark light text on dark panels, or the other way round
     * @param colors each as #rrggbb or rgba(...), by name
     * @param radius how round the corners are, in pixels
     * @param picture whether a picture is behind the panels: the program's own, or the photo
     * @param photoId the user's photo for it, or null
     * @param hue how far the program's picture has its colors turned, in degrees
     * @param saturation how bright its colors stay, 1 for as they are
     */
    public record Palette(boolean dark, Map<String, String> colors, int radius, boolean picture, String photoId,
                          int hue, double saturation) {
    }

    /**
     * What to show now.
     * @param deviceIsDark how the computer is set
     * @return the colors, or null for Classic, whose colors the program has itself
     */
    public Palette shown(boolean deviceIsDark) {
        String id = !followDevice ? theme : deviceIsDark ? DARK : CLASSIC;
        return CLASSIC.equals(id) ? null
                : themes.stream().filter(each -> each.id().equals(id)).findFirst().map(Choice::palette).orElse(null);
    }
}
