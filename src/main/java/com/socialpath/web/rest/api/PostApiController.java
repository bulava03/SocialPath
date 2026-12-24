package com.socialpath.web.rest.api;

import com.socialpath.dto.api.PostResponse;
import com.socialpath.dto.request.NewComment;
import com.socialpath.dto.request.NewPublication;
import com.socialpath.entity.Publication;
import com.socialpath.entity.User;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.CommentsService;
import com.socialpath.service.ThreadPlace;
import com.socialpath.service.ReactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * Publishing and deleting posts and comments. New ones are sent as
 * multipart/form-data: "text" and up to five "media" files. Where a comment
 * lives is read from its thread, so a client never has to say it.
 */
@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostApiController {

    private final CommentsService commentsService;
    private final ReactionService reactions;

    /**
     * Publishes a post: in a group when groupId is given, otherwise on the
     * signed-in user's own page.
     * @param me the signed-in user
     * @param post the text, media and group
     * @return the new post
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse publish(@CurrentUser User me, NewPublication post) throws IOException {
        boolean inGroup = post.getGroupId() != null && !post.getGroupId().isBlank();
        return load(me, inGroup ? commentsService.publishInGroup(me.getLogin(), post)
                : commentsService.publishOnUserPage(me.getLogin(), post));
    }

    @GetMapping("/{postId}")
    public PostResponse post(@CurrentUser User me, @PathVariable Long postId) {
        return load(me, postId);
    }

    @PostMapping("/{postId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse reply(@CurrentUser User me, @PathVariable Long postId, NewComment comment) throws IOException {
        ThreadPlace place = commentsService.placeOf(require(postId));
        comment.setIdPublication(postId);
        if (!place.inGroup()) {
            return load(me, commentsService.commentOnUserPage(me.getLogin(), comment));
        }
        comment.setGroupId(place.groupId().toString());
        return load(me, commentsService.commentInGroup(me.getLogin(), comment));
    }

    /**
     * Deletes a post or comment with all of its replies.
     * @param me the signed-in user
     * @param postId the post or comment
     */
    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser User me, @PathVariable Long postId) {
        ThreadPlace place = commentsService.placeOf(require(postId));
        if (place.inGroup()) {
            commentsService.deleteFromGroup(me.getLogin(), place.groupId().toString(), postId);
        } else {
            commentsService.deleteFromUserPage(me.getLogin(), postId);
        }
    }

    private PostResponse load(User me, Long id) {
        return PostResponse.from(
                reactions.addTo(List.of(commentsService.loadPublication(require(id))), me.getLogin()).getFirst());
    }

    private Publication require(Long id) {
        Publication publication = commentsService.findById(id);
        if (publication == null) {
            throw new ResourceNotFoundException("Post not found");
        }
        return publication;
    }
}
