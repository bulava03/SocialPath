package com.socialpath.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Why an account is blocked, by the names the admin server stores: for a person's conduct, not for one post. */
@Getter
@RequiredArgsConstructor
public enum BlockReason {
    /** One violation was enough. */
    SERIOUS("An especially serious violation"),
    /** There were too many of them. */
    REPEATED("Too many violations"),
    /** The account did nothing but advertise. */
    SPAM_ACCOUNT("The account is used for spam"),
    /** The account pretended to be another person's. */
    FAKE_ACCOUNT("The account pretends to be someone else's"),
    /** The person came back under another name. */
    EVASION("The account was made to get around another block"),
    /** None of these, told in the administrator's words. */
    OTHER("Something else");

    private final String label;
}
