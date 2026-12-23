package com.socialpath.desktop.model;

import java.time.Instant;

/**
 * Something that has happened to the user's posts, appeals or reports.
 * @param id the notification
 * @param text what has happened
 * @param detail more about it, or null
 * @param createdAt when
 * @param unread whether it had not been read before
 * @param decisionId the decision it is about, or null
 * @param reportId the report it is about, or null
 * @param appealable whether it tells about a deletion that can be appealed against now
 */
public record Notification(long id, String text, String detail, Instant createdAt, boolean unread, Long decisionId,
                           Long reportId, boolean appealable) {
}
