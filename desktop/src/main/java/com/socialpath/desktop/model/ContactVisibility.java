package com.socialpath.desktop.model;

/** Who sees a contact. */
public enum ContactVisibility {
    /** Every signed-in user. */
    EVERYONE,
    /** The owner's friends. */
    FRIENDS,
    /** Only the owner. */
    NOBODY
}
