package com.socialpath.desktop.model;

import java.util.List;

/**
 * A portion of replies.
 * @param items the replies, newest first
 * @param nextBefore where the next portion starts, or null at the end
 * @param remaining how many older ones are left
 * @param nextReplies how many of them the next portion brings
 */
public record Replies(List<Post> items, Long nextBefore, long remaining, long nextReplies) {
}
