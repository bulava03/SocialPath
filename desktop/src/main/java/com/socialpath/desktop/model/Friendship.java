package com.socialpath.desktop.model;

/** How the signed-in user relates to another one. */
public enum Friendship {
    /** Nothing between them. */
    NONE,
    /** The signed-in user has asked. */
    REQUEST_SENT,
    /** The other user has asked. */
    REQUEST_RECEIVED,
    /** They are friends. */
    FRIENDS
}
