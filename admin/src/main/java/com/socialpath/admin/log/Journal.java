package com.socialpath.admin.log;

import java.util.Locale;

/** The parts of the log, each a collection in MongoDB. */
public enum Journal {
    /** Appointing and removing administrators; written by the superadmin's program. */
    SUPERADMIN_ACTIONS,
    /** What administrators did: signing in, decisions, answers to appeals. */
    ADMIN_ACTIONS,
    /** Whom this server gave tasks and appeals to. */
    TASK_ASSIGNMENTS;

    public String collection() {
        return name().toLowerCase(Locale.ROOT);
    }
}
