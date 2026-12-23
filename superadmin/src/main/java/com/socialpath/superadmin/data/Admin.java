package com.socialpath.superadmin.data;

import java.time.Instant;

/**
 * An administrator of the site, present or former.
 * @param person who it is
 * @param active whether they are one now
 * @param appointedAt when they were appointed last
 * @param removedAt when they were removed last, or null
 * @param hasPassword whether they have chosen a password on the admin server
 */
public record Admin(Person person, boolean active, Instant appointedAt, Instant removedAt, boolean hasPassword) {
}
