package com.socialpath.dto.response;

import java.time.LocalDateTime;

/**
 * An administrators' decision as the user it is about sees it. Who decided
 * is not told, and the site itself does not know.
 * @param id the decision
 * @param title what was decided
 * @param reason why
 * @param postText the text of the deleted post, or null
 * @param madeAt when, in UTC
 * @param appeal the user's appeal, or null when there is none
 * @param mistaken whether the decision was found mistaken
 * @param conclusion the administrators' answer, or null while there is none
 * @param restorableUntil until when the deleted post can still be put back, in
 *                        UTC, or null when it is back or cannot be
 * @param moot whether the deleted comment has lost its place for good, so the
 *             decision cannot be appealed against and an appeal is closed
 */
public record DecisionView(long id, String title, String reason, String postText, LocalDateTime madeAt,
                           String appeal, boolean mistaken, String conclusion, LocalDateTime restorableUntil, boolean moot) {
}
