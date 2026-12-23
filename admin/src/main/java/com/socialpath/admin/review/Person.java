package com.socialpath.admin.review;

import java.time.LocalDateTime;

/**
 * A user of the site.
 * @param login the login
 * @param name the full name
 * @param imageId the avatar's file, or null
 * @param blockedUntil the end of their block in UTC, or null when they are not blocked
 */
public record Person(String login, String name, String imageId, LocalDateTime blockedUntil) {

    public boolean isBlocked() {
        return blockedUntil != null;
    }

    public boolean isBlockedForever() {
        return isBlocked() && !blockedUntil.isBefore(BlockPeriod.NEVER);
    }
}
