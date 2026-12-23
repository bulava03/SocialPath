package com.socialpath.superadmin.data;

import java.time.Instant;

/**
 * Something the superadmin has done.
 * @param appointed true for appointing an administrator, false for removing one
 * @param person whom
 * @param at when
 */
public record LogEvent(boolean appointed, Person person, Instant at) {
}
