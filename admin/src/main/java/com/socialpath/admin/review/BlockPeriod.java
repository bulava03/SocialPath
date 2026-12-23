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
    /** Until somebody unblocks them. */
    FOREVER("Forever", null);

    /** The end of a block without one; the site knows it by the year. */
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

    LocalDateTime from(LocalDateTime start) {
        return length == null ? NEVER : start.plus(length);
    }
}
