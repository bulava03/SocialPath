package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A decision about a user, with whatever came of it.
 * @param id the decision
 * @param kind DELETE_POST or BLOCK
 * @param admin the login of whoever decided, or null when they are gone
 * @param taskId the task it was made on, or null; the same task means the same case
 * @param reason why, in words
 * @param postText the text of the deleted post, or null
 * @param madeAt when, in UTC
 * @param blockedUntil the end of the block, or null for one without an end
 * @param liftedAt when the block was lifted before its end or the post put back, or null
 * @param mistaken whether it has been overturned
 * @param appeals its appeals so far, the first one first
 * @param over whether a block has run out by itself
 * @param restorableUntil until when the deleted post can be put back, or null when it cannot (any more)
 * @param closedWith the permanent block it was closed with, which is as good as final, or null
 * @param moot whether the deleted comment has lost its place for good, and the decision its subject
 * @param media the files of the deleted post, while it is kept
 */
public record DecisionView(long id, String kind, String admin, Long taskId, String reason, String postText,
                           LocalDateTime madeAt, LocalDateTime blockedUntil, LocalDateTime liftedAt, boolean mistaken,
                           List<Instance> appeals, boolean over, LocalDateTime restorableUntil, Long closedWith, boolean moot,
                           List<Post.Media> media) {

    /**
     * An appeal and its answer. The decision itself is the first instance.
     * @param number 2 or 3
     * @param admin who answered or is to answer, or null
     * @param text the user's words
     * @param status OPEN, UPHELD, OVERTURNED or CLOSED
     * @param conclusion the answer, or null
     */
    public record Instance(int number, String admin, String text, String status, String conclusion) {

        /**
         * Whether this answer makes the decision final.
         * @return true when the third administrator has found it right as well
         */
        public boolean isLastWord() {
            return number == 3 && "UPHELD".equals(status);
        }
    }

    public boolean isFinal() {
        return isClosed() || appeals.stream().anyMatch(Instance::isLastWord);
    }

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

    public boolean isClosed() {
        return closedWith != null;
    }

    /**
     * Whether the decision can be overturned together with another one. What
     * a permanent block has closed can, when that block is found mistaken.
     * @param other the decision that is considered
     * @return true if it can
     */
    public boolean isOpenWith(long other) {
        return !mistaken() && appeals.stream().noneMatch(Instance::isLastWord) && (closedWith == null || closedWith == other);
    }
}
