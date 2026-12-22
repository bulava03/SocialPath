package com.socialpath.desktop.model;

import java.util.List;

/**
 * A portion of a feed.
 * @param items the posts, newest first
 * @param nextBefore where the next portion starts, or null at the end
 */
public record PostPage(List<Post> items, Long nextBefore) {
}
