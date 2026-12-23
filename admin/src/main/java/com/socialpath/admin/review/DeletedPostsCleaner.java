package com.socialpath.admin.review;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Deletes for good the posts that administrators deleted half a year ago. */
@Component
public class DeletedPostsCleaner {

    private static final Logger LOG = LoggerFactory.getLogger(DeletedPostsCleaner.class);

    private final DecisionStore decisions;
    private final TransactionTemplate transaction;

    public DeletedPostsCleaner(DecisionStore decisions, TransactionTemplate transaction) {
        this.decisions = decisions;
        this.transaction = transaction;
    }

    /** One round. */
    @Scheduled(fixedDelayString = "${app.review.cleaning-delay}")
    public void clean() {
        for (Long decision : decisions.expiredPosts()) {
            transaction.executeWithoutResult(status -> decisions.purgePost(decision));
            LOG.info("The post deleted with decision {} is deleted for good", decision);
        }
    }
}
