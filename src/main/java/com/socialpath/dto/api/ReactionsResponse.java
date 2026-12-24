package com.socialpath.dto.api;

import com.socialpath.dto.response.ReactionsView;
import com.socialpath.entity.ReactionKind;

import java.util.Map;

/**
 * The reactions to a post or comment.
 * @param counts how many there are of each kind; kinds nobody has chosen are left out
 * @param mine the signed-in user's own, or null
 * @param open whether one can still react and see who has; after that only the numbers are left
 */
public record ReactionsResponse(Map<ReactionKind, Long> counts, ReactionKind mine, boolean open) {

    /**
     * Converts the reactions.
     * @param reactions the reactions
     * @return the API form
     */
    public static ReactionsResponse from(ReactionsView reactions) {
        return new ReactionsResponse(reactions.counts(), reactions.mine(), reactions.open());
    }
}
