package com.socialpath.theme;

/** The themes to choose from. Stored by name; V15 limits the column to these. */
public enum Theme {
    /** The site's own colors, written out in layout.css; its buttons have had white text from the start. */
    CLASSIC("Classic", Look.light("#e37f22", "#ffffff", "#262626", "#626262", "rgba(0, 0, 0, 0.18)", 0, 1)
            .withWhiteButtons()),
    /** Light text on dark grey, with the site's orange. */
    DARK("Dark", Look.dark("#f0943c", "#1d2229", "#e8eaed", "#a5adb7", "rgba(12, 15, 20, 0.80)", 0, 0.7)),
    /** Light, blue-green. */
    OCEAN("Ocean", Look.light("#0f7490", "#fbfeff", "#17272e", "#546870", "rgba(16, 96, 128, 0.42)", 160, 0.6)),
    /** Dark, green. */
    FOREST("Forest", Look.dark("#86c98f", "#1b2720", "#e6efe8", "#a4b6a9", "rgba(10, 26, 17, 0.76)", 70, 0.6)),
    /** Light, pink. */
    ROSE("Rose", Look.light("#b83260", "#fffafb", "#2e1d23", "#735a62", "rgba(150, 50, 85, 0.34)", -50, 0.7)),
    /** The user's own; how it looks is in their settings. */
    CUSTOM("My theme", null);

    private final String label;
    private final Look look;

    Theme(String label, Look look) {
        this.label = label;
        this.look = look;
    }

    public String getLabel() {
        return label;
    }

    /**
     * What the theme is made of.
     * @return its choices, or null for CUSTOM
     */
    public Look getLook() {
        return look;
    }
}
