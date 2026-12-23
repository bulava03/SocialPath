package com.socialpath.dto.response;

/**
 * The block of the user's account.
 * @param title that it is blocked, and until when
 * @param note what this means for the user
 * @param permanent whether it has no end
 * @param finalDecision whether three administrators have agreed on it
 * @param reason why
 * @param conclusion the last answer to an appeal against it, or null
 */
public record BlockView(String title, String note, boolean permanent, boolean finalDecision, String reason,
                        String conclusion) {

    /**
     * Whether nothing is left to the user but the screen that says so. While
     * a block has an end, deleted posts are still worth appealing for.
     * @return true for a final block without an end
     */
    public boolean isLastWord() {
        return permanent && finalDecision;
    }
}
