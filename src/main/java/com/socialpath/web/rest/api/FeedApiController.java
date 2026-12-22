package com.socialpath.web.rest.api;

import com.socialpath.dto.api.PostPage;
import com.socialpath.dto.response.FeedPage;
import com.socialpath.dto.response.RepliesPage;
import com.socialpath.entity.User;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.service.CommentsService;
import com.socialpath.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reading user feeds and replies as JSON, in the same portions as the pages.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FeedApiController {

    private final UserService userService;
    private final CommentsService commentsService;

    /**
     * A portion of the posts on a user's page.
     * @param login the page owner
     * @param before continue below this post id; absent for the newest posts
     * @return the posts with their first replies
     */
    @GetMapping("/users/{login}/posts")
    public PostPage userPosts(@PathVariable String login, @RequestParam(required = false) Long before) {
        User owner = userService.findByLogin(login);
        if (owner == null || owner.getPendingSince() != null) {
            throw new ResourceNotFoundException("User not found");
        }
        FeedPage feed = commentsService.loadUserFeed(owner.getLogin(), before);
        return PostPage.of(feed.posts(), feed.nextBefore());
    }

    /**
     * A portion of the direct replies to a post or comment.
     * @param id the post or comment
     * @param before continue below this reply id; absent for the newest replies
     * @return the replies, their own replies only counted
     */
    @GetMapping("/posts/{id}/replies")
    public PostPage replies(@PathVariable Long id, @RequestParam(required = false) Long before) {
        if (commentsService.findById(id) == null) {
            throw new ResourceNotFoundException("Post not found");
        }
        RepliesPage page = commentsService.loadReplies(id, before);
        return PostPage.of(page.replies(), page.nextBefore());
    }
}
