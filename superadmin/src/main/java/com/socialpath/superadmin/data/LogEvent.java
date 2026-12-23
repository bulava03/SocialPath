package com.socialpath.superadmin.data;

import java.time.Instant;

/**
 * A line of the log.
 * @param title what happened
 * @param text to whom, and the rest
 * @param at when
 */
public record LogEvent(String title, String text, Instant at) {

    /** The parts of the log; the names are those of the outbox, and in small letters of the collections. */
    public enum Journal {
        /** The superadmin's own actions. */
        SUPERADMIN_ACTIONS("Appointments"),
        /** What administrators did. */
        ADMIN_ACTIONS("Decisions"),
        /** Whom tasks and appeals were given to. */
        TASK_ASSIGNMENTS("Assignments");

        private final String label;

        Journal(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** What the superadmin can do, as the log keeps it. */
    enum Action {
        /** Made somebody an administrator. */
        APPOINT_ADMIN,
        /** Took an administrator's rights away. */
        REMOVE_ADMIN,
        /** Gave a new one-time code, which cancels the password. */
        NEW_CODE
    }
}
