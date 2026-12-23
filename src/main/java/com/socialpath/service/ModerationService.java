package com.socialpath.service;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.dto.response.ReviewTaskView;
import com.socialpath.entity.BlockPeriod;

import java.util.List;

/**
 * Users' reports and what administrators do about them. Every reported thing
 * is one task of one administrator. A refused operation throws
 * {@link com.socialpath.exception.ForbiddenOperationException}; one that
 * makes no sense, IllegalArgumentException.
 */
public interface ModerationService {

    /** What an administrator decides on a task. */
    enum Decision {
        /** Delete the reported post or comment. */
        DELETE,
        /** Block the user, and delete the post if one is reported. */
        BLOCK,
        /** Leave everything as it is. */
        DISMISS
    }

    /**
     * Reports a post or comment. Nobody can report the same one twice.
     * @param reporter the signed-in user
     * @param publicationId the post or comment
     * @param form why
     */
    void reportPublication(String reporter, Long publicationId, ReportForm form);

    /**
     * Reports a user; again only after the earlier report has been reviewed.
     * @param reporter the signed-in user
     * @param login the reported user
     * @param form why
     */
    void reportUser(String reporter, String login, ReportForm form);

    /**
     * The oldest open tasks of an administrator.
     * @param admin their login
     * @return up to 20 tasks
     */
    List<ReviewTaskView> openTasks(String admin);

    /**
     * How many open tasks an administrator has.
     * @param admin their login
     * @return the number
     */
    long countOpenTasks(String admin);

    /**
     * Decides on a task and carries the decision out.
     * @param admin the administrator, who must have the task
     * @param taskId the task
     * @param decision the decision
     * @param period how long to block for, needed only for that
     */
    void decide(String admin, Long taskId, Decision decision, BlockPeriod period);

    /**
     * Blocks a user and signs them out everywhere. Administrators cannot be
     * blocked: they have to be removed first.
     * @param admin the administrator
     * @param login the user
     * @param period for how long
     */
    void block(String admin, String login, BlockPeriod period);

    /**
     * Lifts a block.
     * @param admin the administrator
     * @param login the user
     */
    void unblock(String admin, String login);
}
