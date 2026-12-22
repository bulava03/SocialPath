package com.socialpath.dto.api;

import com.socialpath.dto.response.RepliesPage;

import java.util.List;

/**
 * A portion of the replies to a post or comment.
 * @param items the replies, newest first, with their own first replies
 * @param nextBefore the "before" of the next portion, or null when these are the last
 * @param remaining how many older replies are left
 * @param nextReplies how many of them the next portion brings
 */
public record RepliesResponse(List<PostResponse> items, Long nextBefore, long remaining, long nextReplies) {

    /**
     * Converts a loaded portion.
     * @param page the portion
     * @return the API form
     */
    public static RepliesResponse from(RepliesPage page) {
        return new RepliesResponse(page.replies().stream().map(PostResponse::from).toList(), page.nextBefore(),
                page.hidden(), page.next());
    }
}
