package com.socialpath.dto.api;

import com.socialpath.theme.Look;
import com.socialpath.theme.Palette;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A theme's colors, for a client that is not a browser.
 * @param dark light text on dark panels, or the other way round
 * @param colors each as #rrggbb or rgba(...), by the name of the site's CSS variable
 * @param radius how round the corners are, in pixels
 * @param picture whether a picture is behind the panels: the site's own, or the photo
 * @param photoId the user's photo for it, or null
 * @param hue how far the site's picture has its colors turned, in degrees
 * @param saturation how bright its colors stay, 1 for as they are
 */
public record PaletteResponse(boolean dark, Map<String, String> colors, int radius, boolean picture, String photoId,
                              int hue, double saturation) {

    public static PaletteResponse of(Palette palette) {
        Look look = palette.getLook();
        Map<String, String> colors = new LinkedHashMap<>();
        palette.getColors().forEach((name, value) -> {
            if (value.startsWith("#") || value.startsWith("rgba(") || value.equals("transparent")) {
                colors.put(name, value);
            }
        });
        boolean photo = look.photoId() != null;
        return new PaletteResponse(look.dark(), colors, look.radius(), look.fill() == null, look.photoId(),
                photo ? 0 : look.hue(), photo ? 1 : look.saturation());
    }
}
