package com.socialpath.admin.review;

import com.socialpath.admin.log.ActionLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/** Looks after what is kept of the posts that administrators have deleted, until it is not needed. */
@Component
public class DeletedPostsCleaner {

    private static final Logger LOG = LoggerFactory.getLogger(DeletedPostsCleaner.class);

    private final DecisionStore decisions;
    private final ActionLog log;
    private final TransactionTemplate transaction;

    public DeletedPostsCleaner(DecisionStore decisions, ActionLog log, TransactionTemplate transaction) {
        this.log = log;
        this.decisions = decisions;
        this.transaction = transaction;
    }

    /**
     * Closes the decisions and appeals about comments whose place is gone,
     * because somebody has deleted what they answered. One may leave another
     * without its place in turn, so it goes on until there are none.
     */
    @Scheduled(fixedDelayString = "${app.review.distribution-delay}")
    public void closeMoot() {
        List<DecisionStore.Moot> found;
        while (!(found = decisions.moot()).isEmpty()) {
            for (DecisionStore.Moot each : found) {
                transaction.executeWithoutResult(status -> {
                    decisions.closeMoot(each.id());
                    log.closed("decision", each.id(), each.userLogin(), "PARENT_GONE");
                    if (each.appealId() != null) {
                        log.closed("appeal", each.appealId(), each.userLogin(), "PARENT_GONE");
                    }
                });
            }
        }
    }

    /** Deletes what has been kept long enough: posts after half a year, texts after the last word on them. */
    @Scheduled(fixedDelayString = "${app.review.cleaning-delay}")
    public void clean() {
        for (Long decision : decisions.expiredPosts()) {
            transaction.executeWithoutResult(status -> decisions.purgePost(decision));
            LOG.info("The post deleted with decision {} is deleted for good", decision);
        }
        decisions.settled().forEach(decision -> transaction.executeWithoutResult(status -> decisions.forgetText(decision)));
    }
}
