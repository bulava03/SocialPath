package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A post or a comment, as an administrator sees it.
 * @param id the post
 * @param author the login of whoever wrote it
 * @param parentId what it answers, or null for a post
 * @param text the text, may be null
 * @param createdAt when it was written
 * @param place where it can be read on the site
 * @param media its photos, or its video
 */
public record Post(long id, String author, Long parentId, String text, LocalDateTime createdAt, String place, List<Media> media) {

    /**
     * A photo or a video.
     * @param id the file
     * @param video whether it is a video
     * @param ready false for a video that is not converted yet, or cannot be
     */
    public record Media(String id, boolean video, boolean ready) {
    }
}
