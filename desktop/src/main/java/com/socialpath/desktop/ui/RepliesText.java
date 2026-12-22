package com.socialpath.desktop.ui;

/** The words on the button that stands for the replies not shown yet. */
final class RepliesText {

    private RepliesText() {
    }

    /**
     * Says how many replies a click brings, out of how many are left.
     * @param someShown whether some replies are shown already
     * @param hidden how many are not
     * @param next how many a click brings
     * @return the words
     */
    static String of(boolean someShown, long hidden, long next) {
        String count = String.format(java.util.Locale.ENGLISH, "%,d", hidden);
        if (hidden == 1) {
            return someShown ? "Show the last reply" : "Show 1 reply";
        }
        if (next >= hidden) {
            return someShown ? "Show the last " + count + " replies" : "Show " + count + " replies";
        }
        return someShown ? "Show next " + next + " of " + count + " remaining replies"
                : "Show " + next + " of " + count + " replies";
    }
}
