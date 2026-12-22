package com.socialpath.dto.api;

import com.socialpath.dto.response.PublicationPresentable;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * A post or a comment. Kept apart from the view model of the pages, so a
 * change of a template does not change what API clients receive.
 * @param id the post or comment
 * @param author who wrote it
 * @param text the text, may be null
 * @param createdAt when, in UTC: the client may be in another time zone
 * @param media file ids for /images/{id}: up to five photos or one video
 * @param videoStatus READY, PROCESSING or FAILED for a video, null otherwise
 * @param replies the loaded direct replies, newest first
 * @param hiddenReplies how many direct replies are not loaded
 * @param repliesBefore where to continue loading replies; null to start from the newest
 */
public record PostResponse(Long id, Author author, String text, Instant createdAt, List<String> media,
                           String videoStatus, List<PostResponse> replies, long hiddenReplies,
                           Long repliesBefore) {

    /**
     * The author of a post or comment.
     * @param login the login
     * @param name the name to show
     * @param imageId the avatar's file id for /images/{id}, or null
     */
    public record Author(String login, String name, String imageId) {
    }

    /**
     * Converts a post or comment with its loaded replies.
     * @param post the assembled view model
     * @return the API form
     */
    public static PostResponse from(PublicationPresentable post) {
        return new PostResponse(
                post.getId(),
                new Author(post.getAuthorLogin(), post.getAuthorName(), post.getAuthorImageId()),
                post.getText(),
                // Stored in the server's local time.
                post.getCreatedAt() == null ? null : post.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant(),
                post.getMedia(),
                post.getVideoStatus(),
                post.getPublications().stream().map(PostResponse::from).toList(),
                post.getHiddenReplies(),
                post.getRepliesBefore());
    }
}
