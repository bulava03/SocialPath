package com.socialpath.admin.review;

import java.time.LocalDateTime;

/**
 * A decision about a user, with whatever came of it.
 * @param id the decision
 * @param kind DELETE_POST or BLOCK
 * @param admin the login of whoever decided, or null when they are gone
 * @param taskId the task it was made on, or null; the same task means the same case
 * @param reason why
 * @param postText the text of the deleted post, or null
 * @param madeAt when, in UTC
 * @param blockedUntil the end of the block, or null for one without an end
 * @param liftedAt when the block was lifted before its end, or null
 * @param mistaken whether it has been overturned
 * @param appeal the words of its own appeal, or null
 * @param conclusion the answer to that appeal, or null
 * @param over whether a block has run out by itself
 */
public record DecisionView(long id, String kind, String admin, Long taskId, Reason reason, String postText,
                           LocalDateTime madeAt, LocalDateTime blockedUntil, LocalDateTime liftedAt, boolean mistaken,
                           String appeal, String conclusion, boolean over) {

    public boolean isBlock() {
        return "BLOCK".equals(kind);
    }

    /**
     * Whether overturning the decision changes anything but the record.
     * @return true for a block that is still on
     */
    public boolean isInForce() {
        return isBlock() && liftedAt == null && !over;
    }
}
