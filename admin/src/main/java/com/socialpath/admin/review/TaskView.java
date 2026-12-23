package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A review task as its administrator sees it.
 * @param id the task
 * @param user who the report is about
 * @param post the reported post or comment, or null when the user is reported
 * @param reports what people say about it, without telling who they are
 * @param mainReason the reason most of them give
 * @param record how often the user has been punished before
 */
public record TaskView(long id, Person user, Post post, List<Reported> reports, Reason mainReason,
                       UserRecord record) {

    /**
     * One report.
     * @param reason the reason as shown
     * @param comment the reporter's words, or null
     * @param createdAt when it was sent, in UTC
     */
    public record Reported(String reason, String comment, LocalDateTime createdAt) {
    }
}
