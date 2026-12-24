package com.socialpath.desktop.model;

/** What a person can answer a post or comment with in one click, in the order it is offered. */
public enum ReactionKind {
    /** A star. */
    LIKE("Like"),
    /** A heart. */
    LOVE("Love"),
    /** A laugh. */
    LAUGH("Haha"),
    /** A flash of lightning. */
    WOW("Wow"),
    /** A cloud with rain. */
    SAD("Sad");

    private final String label;

    ReactionKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
