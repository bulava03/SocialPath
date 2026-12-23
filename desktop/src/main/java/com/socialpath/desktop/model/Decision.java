package com.socialpath.desktop.model;

import java.time.Instant;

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
public record Decision(long id, String title, String reason, String postText, Instant madeAt, Instant restorableUntil,
                       String appeal, String conclusion, boolean mistaken, boolean moot) {

    public boolean canBeAppealed() {
        return appeal == null && !mistaken && !moot;
    }
}
