package com.socialpath.desktop.model;

import java.time.Instant;
import java.util.List;

/**
 * A post or a comment.
 * @param id its id
 * @param author who wrote it
 * @param text the text, may be null
 * @param createdAt when it was published
 * @param media file ids: up to five photos or one video
 * @param videoStatus the state of a video, null when there is none
 * @param replies the loaded replies, newest first
 * @param hiddenReplies how many more replies there are
 * @param nextReplies how many of them come with the next portion
 * @param repliesBefore where the next portion starts, null for the newest
 * @param reactions the reactions to it
 */
public record Post(long id, Author author, String text, Instant createdAt, List<String> media,
                   VideoStatus videoStatus, List<Post> replies, long hiddenReplies, long nextReplies,
                   Long repliesBefore, Reactions reactions) {

    /**
     * Who wrote a post.
     * @param login the login
     * @param name the name to show
     * @param imageId the avatar's file id, or null
     */
    public record Author(String login, String name, String imageId) {
    }

    /** The server converts videos in the background. */
    public enum VideoStatus {
        /** Can be played. */
        READY,
        /** Still being converted. */
        PROCESSING,
        /** Could not be converted. */
        FAILED
    }
}
