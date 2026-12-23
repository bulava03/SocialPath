package com.socialpath.dto.api;

import com.socialpath.entity.User;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The password was right, but the account is blocked.
 * @param error what to tell the user
 * @param appealPass sent as a bearer token, it opens /api/decisions for half an hour, and nothing else
 */
public record AccountBlocked(String error, String appealPass) {

    /** Blocks without an end are stored with this year. */
    private static final int FOREVER = 9999;
    private static final DateTimeFormatter END = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);

    /**
     * Describes the block of an account.
     * @param user the account, blocked now
     * @param appealPass the pass for its appeals
     * @return the answer to signing in
     */
    public static AccountBlocked of(User user, String appealPass) {
        return new AccountBlocked(user.getBan().getYear() == FOREVER ? "This account is blocked."
                : "This account is blocked until " + END.format(user.getBan()) + " (UTC).", appealPass);
    }
}
