package com.socialpath.desktop.model;

import java.time.Instant;
import java.util.List;

/**
 * An administrators' decision about the user.
 * @param id the decision
 * @param title what was decided and how it stands now
 * @param reason why
 * @param postText the text of the deleted post, or null
 * @param madeAt when
 * @param restorableUntil until when the deleted post can still be put back, or null
 * @param state whether it can be appealed against, or why not
 * @param confirmed how many administrators have found it right; three make it final
 * @param appeals the user's appeals with the answers, the first one first
 * @param note why it was found mistaken along with another, or why there is nothing to appeal for or it is final,
 *             or null
 */
public record Decision(long id, String title, String reason, String postText, Instant madeAt, Instant restorableUntil,
                       State state, int confirmed, List<Appeal> appeals, String note) {

    /** How a decision stands. */
    public enum State {
        /** It can be appealed against. */
        APPEALABLE,
        /** An appeal is being considered. */
        CONSIDERED,
        /** Three administrators have found it right. */
        FINAL,
        /** It was found mistaken. */
        MISTAKEN,
        /** What the comment was under is gone, so there is nothing to appeal for. */
        MOOT
    }

    /**
     * An appeal.
     * @param text the user's words
     * @param conclusion the answer, or null
     */
    public record Appeal(String text, String conclusion) {
    }
}
