package com.socialpath.dto.api;

import com.socialpath.dto.response.PublicationPresentable;

import java.util.List;

/**
 * One portion of a feed or of the replies to a post, newest first.
 * @param items the posts or comments
 * @param nextBefore pass as "before" for the next portion; null when there is nothing older
 */
public record PostPage(List<PostResponse> items, Long nextBefore) {

    /**
     * Converts a loaded portion.
     * @param posts the posts or comments
     * @param nextBefore where the next portion starts, or null
     * @return the API form
     */
    public static PostPage of(List<PublicationPresentable> posts, Long nextBefore) {
        return new PostPage(posts.stream().map(PostResponse::from).toList(), nextBefore);
    }
}
