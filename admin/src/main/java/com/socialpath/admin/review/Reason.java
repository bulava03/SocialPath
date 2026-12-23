package com.socialpath.admin.review;

/** Why something is reported or decided; the same names as on the site. */
public enum Reason {
    /** Advertising and the like. */
    SPAM("Spam"),
    /** Insults or threats. */
    ABUSE("Insults or threats"),
    /** Violence, nudity and other content that does not belong there. */
    INAPPROPRIATE("Inappropriate content"),
    /** Someone presents themselves as another person. */
    IMPERSONATION("Pretends to be someone else"),
    /** Anything else. */
    OTHER("Something else");

    private final String label;

    Reason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
