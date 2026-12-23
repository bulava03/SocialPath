package com.socialpath.desktop.model;

import java.time.Instant;

/**
 * A report the user has sent.
 * @param post whether it is about a post or comment, and not about the user
 * @param login who it is about
 * @param name their name
 * @param text the text of the post while it is on the site, or null
 * @param reason the chosen reason
 * @param comment the user's words, or null
 * @param createdAt when it was sent
 * @param state what has become of it
 * @param closedAt when it was closed, or null while it is considered
 */
public record SentReport(boolean post, String login, String name, String text, String reason, String comment,
                         Instant createdAt, String state, Instant closedAt) {
}
