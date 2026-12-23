package com.socialpath.exception;

import com.socialpath.entity.User;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Thrown when someone with a blocked account signs in through the API. On the
 * site they are taken to the page with the decision instead.
 */
public class UserBannedException extends RuntimeException {

    /** Blocks without an end are stored with this year. */
    private static final int FOREVER = 9999;
    private static final String APPEAL = " To appeal, sign in on the site.";
    private static final DateTimeFormatter END = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);

    public UserBannedException(String message) {
        super(message);
    }

    /**
     * Refuses a blocked account.
     * @param user who signs in
     * @throws UserBannedException telling until when it is blocked
     */
    public static void throwIfBlocked(User user) {
        if (user.isBlocked()) {
            throw new UserBannedException(user.getBan().getYear() == FOREVER ? "This account is blocked." + APPEAL
                    : "This account is blocked until " + END.format(user.getBan()) + " (UTC)." + APPEAL);
        }
    }
}
