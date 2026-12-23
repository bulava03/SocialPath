package com.socialpath.superadmin.data;

import java.time.Instant;

/**
 * Something the superadmin has done.
 * @param action what
 * @param person to whom
 * @param at when
 */
public record LogEvent(Action action, Person person, Instant at) {

    /** What the superadmin can do; the names are what the log keeps. */
    public enum Action {
        /** Made somebody an administrator. */
        APPOINT_ADMIN("Appointed"),
        /** Took an administrator's rights away. */
        REMOVE_ADMIN("Removed"),
        /** Gave a new one-time code, which cancels the password. */
        NEW_CODE("New code");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
