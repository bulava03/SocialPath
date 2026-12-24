package com.socialpath.web.rest.api;

import com.socialpath.dto.api.ReactionsResponse;
import com.socialpath.dto.response.ReactionPeople;
import com.socialpath.entity.ReactionKind;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.ReactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reactions to posts and comments. */
@RestController
@RequestMapping("/api/posts/{postId}")
@RequiredArgsConstructor
public class ReactionApiController {

    private final ReactionService reactions;

    /**
     * A reaction.
     * @param kind LIKE, LOVE, LAUGH, WOW or SAD
     */
    public record Reaction(ReactionKind kind) {
    }

    /**
     * Reacts, instead of any earlier reaction of the user.
     * @param me the signed-in user
     * @param postId the post or comment
     * @param reaction the reaction
     * @return the reactions as they are now
     */
    @PutMapping("/reaction")
    public ReactionsResponse react(@CurrentUser User me, @PathVariable Long postId, @RequestBody Reaction reaction) {
        if (reaction.kind() == null) {
            throw new IllegalArgumentException("Choose a reaction.");
        }
        return ReactionsResponse.from(reactions.react(me.getLogin(), postId, reaction.kind()));
    }

    @DeleteMapping("/reaction")
    public ReactionsResponse takeBack(@CurrentUser User me, @PathVariable Long postId) {
        return ReactionsResponse.from(reactions.react(me.getLogin(), postId, null));
    }

    @GetMapping("/reactions")
    public ReactionPeople people(@PathVariable Long postId, @RequestParam(required = false) Long before) {
        return reactions.people(postId, before);
    }
}
