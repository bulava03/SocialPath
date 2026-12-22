package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * What the posts of one feed share.
 * @param session the session
 * @param navigator opens other pages
 * @param canDelete tells whether the user may delete a post or comment
 * @param composers the open forms, to know about unsent drafts
 */
record FeedContext(Session session, Navigator navigator, Predicate<Post> canDelete, List<Composer> composers) {

    FeedContext(Session session, Navigator navigator, Predicate<Post> canDelete) {
        this(session, navigator, canDelete, new ArrayList<>());
    }

    boolean hasDrafts() {
        composers.removeIf(composer -> composer.getScene() == null);
        return composers.stream().anyMatch(Composer::hasDraft);
    }
}
