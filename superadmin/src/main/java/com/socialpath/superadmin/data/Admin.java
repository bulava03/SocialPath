package com.socialpath.superadmin.data;

import java.time.Instant;

/**
 * An administrator of the site, present or former.
 * @param person who it is
 * @param active whether they are one now
 * @param appointedAt when they were appointed last
 * @param removedAt when they were removed last, or null
 * @param hasPassword whether they have chosen a password on the admin server
 * @param decisions how many decisions they have made about users
 * @param appealed how many of them were appealed against
 * @param mistaken how many were found mistaken
 */
public record Admin(Person person, boolean active, Instant appointedAt, Instant removedAt, boolean hasPassword,
                    int decisions, int appealed, int mistaken) {
}
