package com.socialpath.desktop.model;

/**
 * The block of the user's account.
 * @param title that it is blocked, and until when
 * @param note what this means for the user
 * @param permanent whether it has no end
 * @param finalDecision whether three administrators have agreed on it
 * @param reason why, or null
 * @param conclusion the last answer to an appeal against it, or null
 * @param lastWord whether there is nothing left but the screen that says so
 */
public record Block(String title, String note, boolean permanent, boolean finalDecision, String reason,
                    String conclusion, boolean lastWord) {
}
