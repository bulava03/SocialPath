package com.socialpath.admin.review;

/** What an administrator decides on a task. */
public enum Decision {
    /** Delete the reported post or comment. */
    DELETE("DELETED"),
    /** Block the user, and delete the post if one is reported. */
    BLOCK("BLOCKED"),
    /** Leave everything as it is. */
    DISMISS("DISMISSED");

    /** How the task ends, as it is stored. */
    private final String status;

    Decision(String status) {
        this.status = status;
    }

    String status() {
        return status;
    }
}
