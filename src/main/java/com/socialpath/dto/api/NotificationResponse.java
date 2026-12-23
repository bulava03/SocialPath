package com.socialpath.dto.api;

import com.socialpath.dto.response.NotificationView;

import java.time.Instant;
import java.time.ZoneOffset;

/**
 * Something that has happened to the user's posts, appeals or reports.
 * @param id the notification
 * @param text what has happened
 * @param detail more about it, or null
 * @param createdAt when
 * @param unread whether it has not been read yet
 * @param decisionId the decision it is about, or null
 * @param reportId the report it is about, or null
 * @param appealable whether it tells about a deletion that can be appealed against now
 */
public record NotificationResponse(long id, String text, String detail, Instant createdAt, boolean unread,
                                   Long decisionId, Long reportId, boolean appealable) {

    public static NotificationResponse from(NotificationView notification) {
        return new NotificationResponse(notification.id(), notification.text(), notification.detail(),
                notification.createdAt().toInstant(ZoneOffset.UTC), notification.unread(), notification.decisionId(),
                notification.reportId(), notification.appealable());
    }
}
