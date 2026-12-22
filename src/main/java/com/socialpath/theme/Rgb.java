package com.socialpath.theme;

import java.util.Locale;

/**
 * A color, with what is needed to work a theme out of a few chosen ones.
 * @param red 0 to 255
 * @param green 0 to 255
 * @param blue 0 to 255
 */
public record Rgb(int red, int green, int blue) {

    /** Plain white. */
    public static final Rgb WHITE = new Rgb(255, 255, 255);
    /** Plain black. */
    public static final Rgb BLACK = new Rgb(0, 0, 0);

    /**
     * Reads a color as the browser's color field sends it.
     * @param hex e.g. #e37f22
     * @return the color
     */
    public static Rgb of(String hex) {
        int value = Integer.parseInt(hex.substring(1), 16);
        return new Rgb(value >> 16 & 0xff, value >> 8 & 0xff, value & 0xff);
    }

    /**
     * Moves this color toward another one.
     * @param other the other color
     * @param share how far: 0 leaves this color, 1 gives the other
     * @return the color between them
     */
    public Rgb mix(Rgb other, double share) {
        return new Rgb(between(red, other.red, share), between(green, other.green, share),
                between(blue, other.blue, share));
    }

    private static int between(int from, int to, double share) {
        return (int) Math.round(from + (to - from) * share);
    }

    /**
     * How well one color is read on the other, as WCAG defines it.
     * @param other the other color
     * @return from 1 (the same) to 21 (black on white); text needs 4.5
     */
    public double contrast(Rgb other) {
        double one = luminance();
        double two = other.luminance();
        return (Math.max(one, two) + 0.05) / (Math.min(one, two) + 0.05);
    }

    private double luminance() {
        return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue);
    }

    private static double linear(int channel) {
        double share = channel / 255.0;
        return share <= 0.03928 ? share / 12.92 : Math.pow((share + 0.055) / 1.055, 2.4);
    }

    /**
     * This color, made darker or lighter until it can be read as text.
     * @param background what it is written on
     * @param toward black or white
     * @return the first shade with enough contrast
     */
    public Rgb readableOn(Rgb background, Rgb toward) {
        Rgb shade = this;
        for (double share = 0.05; shade.contrast(background) < 4.5 && share <= 1; share += 0.05) {
            shade = mix(toward, share);
        }
        return shade;
    }

    public String hex() {
        return "#%02x%02x%02x".formatted(red, green, blue);
    }

    /**
     * This color, partly transparent, as CSS writes it.
     * @param opacity 0 to 1
     * @return e.g. rgba(227, 127, 34, 0.12)
     */
    public String alpha(double opacity) {
        return String.format(Locale.ROOT, "rgba(%d, %d, %d, %.2f)", red, green, blue, opacity);
    }
}
