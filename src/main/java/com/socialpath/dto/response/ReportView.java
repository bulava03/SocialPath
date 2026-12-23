package com.socialpath.dto.response;

import java.time.LocalDateTime;

/**
 * A report as whoever sent it sees it.
 * @param id the report
 * @param post whether it is about a post or comment, and not about the user
 * @param login who it is about
 * @param name their name
 * @param text the text of the post while it is on the site, or null
 * @param reason the chosen reason
 * @param comment the reporter's words, or null
 * @param createdAt when it was sent, in UTC
 * @param state what has become of it
 * @param closedAt when it was closed, in UTC, or null while it is considered
 */
public record ReportView(long id, boolean post, String login, String name, String text, String reason, String comment,
                         LocalDateTime createdAt, String state, LocalDateTime closedAt) {
}
