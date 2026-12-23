package com.socialpath.admin.review;

/**
 * Why a user is blocked. A block answers for a person's conduct, not for one
 * post; the post, if there is one, is deleted with a reason of its own.
 */
public enum BlockReason {
    /** One violation was enough. */
    SERIOUS("An especially serious violation"),
    /** There were too many of them, whatever each was. */
    REPEATED("Too many violations"),
    /** The account does nothing but advertise. */
    SPAM_ACCOUNT("The account is used for spam"),
    /** The account pretends to be another person's. */
    FAKE_ACCOUNT("The account pretends to be someone else's"),
    /** The person has come back under another name. */
    EVASION("The account was made to get around another block"),
    /** None of these: the administrator explains. */
    OTHER("Something else");

    private final String label;

    BlockReason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
