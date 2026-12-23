package com.socialpath.dto.api;

import com.socialpath.dto.response.DecisionView;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/**
 * An administrators' decision about the user.
 * @param id the decision
 * @param title what was decided and how it stands now
 * @param reason why
 * @param postText the text of the deleted post, or null
 * @param madeAt when
 * @param restorableUntil until when the deleted post can still be put back, or null
 * @param state whether it can be appealed against, or why not
 * @param confirmed how many administrators have found it right; three make it final
 * @param appeals the user's appeals with the answers, the first one first
 * @param note the conclusion of another appeal this decision was found mistaken with, or why there is nothing
 *             to appeal for or the decision is final, or null
 */
public record DecisionResponse(long id, String title, String reason, String postText, Instant madeAt,
                               Instant restorableUntil, DecisionView.State state, int confirmed,
                               List<DecisionView.Appeal> appeals, String note) {

    public static DecisionResponse from(DecisionView decision) {
        return new DecisionResponse(decision.id(), decision.title(), decision.reason(), decision.postText(),
                decision.madeAt().toInstant(ZoneOffset.UTC),
                decision.restorableUntil() == null ? null : decision.restorableUntil().toInstant(ZoneOffset.UTC),
                decision.state(), decision.confirmed(), decision.appeals(), decision.note());
    }
}
