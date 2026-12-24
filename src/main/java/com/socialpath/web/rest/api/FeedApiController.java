package com.socialpath.web.rest.api;

import com.socialpath.dto.api.PostPage;
import com.socialpath.dto.api.RepliesResponse;
import com.socialpath.dto.response.FeedPage;
import com.socialpath.dto.response.LatestActivity;
import com.socialpath.dto.response.RepliesPage;
import com.socialpath.entity.User;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.CommentsService;
import com.socialpath.service.GroupService;
import com.socialpath.service.UserService;
import com.socialpath.service.ReactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reading user and group feeds and replies as JSON, in the same portions as the pages.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FeedApiController {

    private final UserService userService;
    private final GroupService groupService;
    private final CommentsService commentsService;
    private final ReactionService reactions;

    /**
     * A portion of the posts on a user's page.
     * @param me the signed-in user
     * @param login the page owner
     * @param before continue below this post id; absent for the newest posts
     * @return the posts with their first replies
     */
    @GetMapping("/users/{login}/posts")
    public PostPage userPosts(@CurrentUser User me, @PathVariable String login, @RequestParam(required = false) Long before) {
        FeedPage feed = commentsService.loadUserFeed(requireUser(login).getLogin(), before);
        return PostPage.of(reactions.addTo(feed.posts(), me.getLogin()), feed.nextBefore());
    }

    @GetMapping("/groups/{groupId}/posts")
    public PostPage groupPosts(@CurrentUser User me, @PathVariable String groupId, @RequestParam(required = false) Long before) {
        FeedPage feed = commentsService.loadGroupFeed(groupService.getGroup(groupId).getId(), before);
        return PostPage.of(reactions.addTo(feed.posts(), me.getLogin()), feed.nextBefore());
    }

    /**
     * The newest post by someone else on a user's page: an open feed asks
     * for it now and then, to notice new posts.
     * @param me the signed-in user, whose own posts are not news
     * @param login the page owner
     * @return the post's id, 0 when there is none
     */
    @GetMapping("/users/{login}/posts/latest")
    public LatestActivity latestUserPost(@CurrentUser User me, @PathVariable String login) {
        return new LatestActivity(commentsService.latestUserFeedActivity(requireUser(login).getLogin(), me.getLogin()));
    }

    @GetMapping("/groups/{groupId}/posts/latest")
    public LatestActivity latestGroupPost(@CurrentUser User me, @PathVariable String groupId) {
        return new LatestActivity(commentsService.latestGroupFeedActivity(groupService.getGroup(groupId).getId(),
                me.getLogin()));
    }

    /**
     * A portion of the direct replies to a post or comment.
     * @param me the signed-in user
     * @param id the post or comment
     * @param before continue below this reply id; absent for the newest replies
     * @return the replies, their own replies only counted
     */
    @GetMapping("/posts/{id}/replies")
    public RepliesResponse replies(@CurrentUser User me, @PathVariable Long id, @RequestParam(required = false) Long before) {
        if (commentsService.findById(id) == null) {
            throw new ResourceNotFoundException("Post not found");
        }
        RepliesPage page = commentsService.loadReplies(id, before);
        reactions.addTo(page.replies(), me.getLogin());
        return RepliesResponse.from(page);
    }

    private User requireUser(String login) {
        User user = userService.findByLogin(login);
        if (user == null || user.getPendingSince() != null) {
            throw new ResourceNotFoundException("User not found");
        }
        return user;
    }
}
