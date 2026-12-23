package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.util.List;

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
 * @param liftedAt when the block was lifted before its end or the post put back, or null
 * @param mistaken whether it has been overturned
 * @param appeal the words of its own appeal, or null
 * @param conclusion the answer to that appeal, or null
 * @param over whether a block has run out by itself
 * @param restorableUntil until when the deleted post is kept, or null when it is not (any more)
 * @param moot whether the deleted comment has lost its place for good, and the decision its subject
 * @param media the files of the deleted post, while it is kept
 */
public record DecisionView(long id, String kind, String admin, Long taskId, Reason reason, String postText,
                           LocalDateTime madeAt, LocalDateTime blockedUntil, LocalDateTime liftedAt, boolean mistaken,
                           String appeal, String conclusion, boolean over, LocalDateTime restorableUntil, boolean moot,
                           List<Post.Media> media) {

    public boolean isBlock() {
        return "BLOCK".equals(kind);
    }

    /**
     * Whether overturning the decision changes anything but the record.
     * @return true for a block that is still on, and for a post that is still kept
     */
    public boolean isInForce() {
        return isBlock() ? liftedAt == null && !over : isRestorable();
    }

    public boolean isRestorable() {
        return restorableUntil != null;
    }
}
