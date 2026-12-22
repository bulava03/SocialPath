package com.socialpath.theme;

/**
 * The few choices a theme is made of; {@link Palette} works out the rest.
 * @param dark light text on dark panels, or the other way round
 * @param accent buttons, links and whatever else stands out
 * @param onAccent the text on buttons, or null for whichever is easier to read
 * @param surface the panels
 * @param text the text on them
 * @param muted the less important text
 * @param shade what covers the picture, so the panels stand out
 * @param hue how far the picture's colors are turned, in degrees
 * @param saturation how bright the picture's colors stay, 1 for as they are
 * @param fill a color instead of the picture, or null
 * @param photoId a photo instead of the site's picture, or null
 * @param opacity how solid the panels are, 0 to 1
 * @param radius how round the corners are, in pixels
 */
public record Look(boolean dark, Rgb accent, Rgb onAccent, Rgb surface, Rgb text, Rgb muted, String shade, int hue,
                   double saturation, Rgb fill, String photoId, double opacity, int radius) {

    /** The site's corners and panels. */
    private static final int RADIUS = 16;
    private static final double OPACITY = 0.95;

    static Look light(String accent, String surface, String text, String muted, String shade, int hue,
                      double saturation) {
        return new Look(false, Rgb.of(accent), null, Rgb.of(surface), Rgb.of(text), Rgb.of(muted), shade, hue, saturation,
                null, null, OPACITY, RADIUS);
    }

    static Look dark(String accent, String surface, String text, String muted, String shade, int hue,
                     double saturation) {
        return new Look(true, Rgb.of(accent), null, Rgb.of(surface), Rgb.of(text), Rgb.of(muted), shade, hue, saturation,
                null, null, OPACITY, RADIUS);
    }

    /**
     * The same theme with white text on buttons, however light they are.
     * @return the changed look
     */
    Look withWhiteButtons() {
        return new Look(dark, accent, Rgb.WHITE, surface, text, muted, shade, hue, saturation, fill, photoId, opacity,
                radius);
    }
}
