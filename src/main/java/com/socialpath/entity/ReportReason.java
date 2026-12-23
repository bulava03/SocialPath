package com.socialpath.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Why a post or a user is reported; stored by name. */
@Getter
@RequiredArgsConstructor
public enum ReportReason {
    /** Advertising and the like. */
    SPAM("Spam"),
    /** Insults or threats. */
    ABUSE("Insults or threats"),
    /** Violence, nudity and other content that does not belong here. */
    INAPPROPRIATE("Inappropriate content"),
    /** Someone presents themselves as another person. */
    IMPERSONATION("Pretends to be someone else"),
    /** Anything else, told in the comment. */
    OTHER("Something else");

    private final String label;
}
