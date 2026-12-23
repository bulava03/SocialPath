package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.time.Period;

/** How long a user can be blocked for. */
public enum BlockPeriod {
    /** One day. */
    DAY("1 day", Period.ofDays(1)),
    /** A week. */
    WEEK("1 week", Period.ofWeeks(1)),
    /** A month. */
    MONTH("1 month", Period.ofMonths(1)),
    /** Without an end: until somebody unblocks them or they win an appeal. */
    FOREVER("Forever", null);

    /** How a block without an end is told to the site. */
    static final LocalDateTime NEVER = LocalDateTime.of(9999, 12, 31, 0, 0);

    private final String label;
    private final Period length;

    BlockPeriod(String label, Period length) {
        this.label = label;
        this.length = length;
    }

    public String getLabel() {
        return label;
    }

    /**
     * When a block ends.
     * @param start when it starts
     * @return its end, or null for one without an end
     */
    LocalDateTime from(LocalDateTime start) {
        return length == null ? null : start.plus(length);
    }
}
