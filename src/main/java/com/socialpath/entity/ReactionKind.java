package com.socialpath.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** What a person can answer a post or comment with in one click, in the order it is offered. */
@Getter
@RequiredArgsConstructor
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

    /**
     * The icon's name in layout.css.
     * @return the name after --icon-
     */
    public String getIcon() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
