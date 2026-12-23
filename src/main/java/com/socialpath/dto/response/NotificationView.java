package com.socialpath.dto.response;

import java.time.LocalDateTime;

/**
 * Something that has happened to the user's posts, appeals or reports.
 * @param id the notification
 * @param text what has happened
 * @param detail more about it, such as the text of the post, or null
 * @param createdAt when, in UTC
 * @param unread whether the user has not seen it yet
 * @param decisionId the decision it is about, or null
 * @param reportId the report it is about, or null
 * @param appealable whether it tells about a deletion that can be appealed against now
 */
public record NotificationView(long id, String text, String detail, LocalDateTime createdAt, boolean unread,
                               Long decisionId, Long reportId, boolean appealable) {

    public String getLink() {
        if (decisionId != null) {
            return "/decisions#decision-" + decisionId;
        }
        return reportId == null ? null : "/reports#report-" + reportId;
    }
}
