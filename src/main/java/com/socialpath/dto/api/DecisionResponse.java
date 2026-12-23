package com.socialpath.dto.api;

import com.socialpath.dto.response.DecisionView;

import java.time.Instant;
import java.time.ZoneOffset;

/**
 * An administrators' decision about the user.
 * @param id the decision
 * @param title what was decided and how it stands now
 * @param reason why
 * @param postText the text of the deleted post, or null
 * @param madeAt when
 * @param restorableUntil until when the deleted post can still be put back, or null
 * @param appeal the user's appeal, or null
 * @param conclusion the answer to it, or null
 * @param mistaken whether the decision was found mistaken
 * @param moot whether what the comment was under is gone, so that there is nothing to appeal for
 */
public record DecisionResponse(long id, String title, String reason, String postText, Instant madeAt,
                               Instant restorableUntil, String appeal, String conclusion, boolean mistaken,
                               boolean moot) {

    public static DecisionResponse from(DecisionView decision) {
        return new DecisionResponse(decision.id(), decision.title(), decision.reason(), decision.postText(),
                decision.madeAt().toInstant(ZoneOffset.UTC),
                decision.restorableUntil() == null ? null : decision.restorableUntil().toInstant(ZoneOffset.UTC),
                decision.appeal(), decision.conclusion(), decision.mistaken(), decision.moot());
    }
}
