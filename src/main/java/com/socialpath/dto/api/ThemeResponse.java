package com.socialpath.dto.api;

import com.socialpath.entity.UserTheme;
import com.socialpath.theme.Background;
import com.socialpath.theme.Palette;
import com.socialpath.theme.Theme;

import java.util.Arrays;
import java.util.List;

/**
 * The user's theme and all there are to choose from.
 * @param theme the chosen one
 * @param followDevice show CLASSIC or DARK as the device is set, instead of it
 * @param custom the settings of the user's own theme
 * @param themes every theme, the user's own included
 */
public record ThemeResponse(Theme theme, boolean followDevice, Custom custom, List<Choice> themes) {

    /**
     * The settings of the user's own theme.
     * @param dark its base: Dark or Classic
     * @param accent the main color
     * @param background what is behind the panels
     * @param fill the page's color, with the COLOR background
     * @param photoId the last uploaded photo, or null
     * @param panelOpacity how solid the panels are, in percent
     * @param cornerRadius how round the corners are, in pixels
     */
    public record Custom(boolean dark, String accent, Background background, String fill, String photoId,
                         int panelOpacity, int cornerRadius) {
    }

    /**
     * A theme to choose.
     * @param id what to send to choose it
     * @param label its name
     * @param palette its colors
     */
    public record Choice(Theme id, String label, PaletteResponse palette) {
    }

    public static ThemeResponse of(UserTheme mine) {
        List<Choice> themes = Arrays.stream(Theme.values())
                .map(theme -> new Choice(theme, theme.getLabel(),
                        PaletteResponse.of(Palette.of(mine.lookOf(theme)))))
                .toList();
        return new ThemeResponse(mine.getTheme(), mine.isFollowDevice(),
                new Custom(mine.isDark(), mine.getAccent(), mine.getBackground(), mine.getFill(), mine.getPhotoId(),
                        mine.getPanelOpacity(), mine.getCornerRadius()), themes);
    }
}
