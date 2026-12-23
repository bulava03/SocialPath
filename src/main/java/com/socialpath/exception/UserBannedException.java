package com.socialpath.exception;

import com.socialpath.entity.User;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Thrown when someone with a blocked account signs in, so the message can be
 * surfaced consistently instead of being re-checked by hand in every way in.
 */
public class UserBannedException extends RuntimeException {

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
            throw new UserBannedException(user.isBlockedForever() ? "This account is blocked."
                    : "This account is blocked until " + END.format(user.getBan()) + ".");
        }
    }
}
