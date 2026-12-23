package com.socialpath.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * An administrators' decision as the user it is about sees it. Who decided
 * is not told, and the site itself does not know.
 * @param id the decision
 * @param title what was decided
 * @param reason why
 * @param postText the text of the deleted post, or null
 * @param madeAt when, in UTC
 * @param restorableUntil until when the deleted post can still be put back, in
 *                        UTC, or null when it is back or cannot be
 * @param state how it stands
 * @param confirmed how many different administrators have found it right, of three
 * @param appeals the user's appeals, the first one first
 * @param note the conclusion of another appeal this decision was found mistaken with, or why there is nothing
 *             to appeal for or the decision is final, or null
 */
public record DecisionView(long id, String title, String reason, String postText, LocalDateTime madeAt,
                           LocalDateTime restorableUntil, State state, int confirmed, List<Appeal> appeals, String note) {

    /** How many administrators have to agree for a decision to be final. */
    public static final int INSTANCES = 3;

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

    public boolean isAppealable() {
        return state == State.APPEALABLE;
    }
}
