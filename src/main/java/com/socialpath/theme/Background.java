package com.socialpath.theme;

/** What is behind the panels in a user's own theme. Stored by name; V15 limits the column to these. */
public enum Background {
    /** The site's own picture. */
    PICTURE("SocialPath picture"),
    /** One color all over. */
    COLOR("One color"),
    /** A photo the user uploaded. */
    PHOTO("My photo");

    private final String label;

    Background(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
