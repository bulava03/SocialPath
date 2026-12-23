package com.socialpath.service;

import com.socialpath.repository.ReviewTaskRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

/**
 * Gives review tasks to administrators: each to the one with the fewest open
 * ones. It runs every few seconds instead of on an event, because
 * administrators are removed past the site, right in the database; the tasks
 * of a removed one are simply found without a valid owner in the next round.
 */
@Slf4j
@Component
public class TaskDistributor {

    private final ReviewTaskRepository tasks;
    private final TransactionTemplate transaction;

    public TaskDistributor(ReviewTaskRepository tasks, TransactionTemplate transaction) {
        this.tasks = tasks;
        this.transaction = transaction;
    }

    /** Closes the tasks about deleted posts and gives out the ones nobody has. */
    @Scheduled(fixedDelayString = "${app.moderation.distribution-delay:5s}")
    public void distribute() {
        transaction.executeWithoutResult(status -> tasks.closeGone(LocalDateTime.now()));
        for (Long id : tasks.findMisplaced()) {
            transaction.executeWithoutResult(status -> give(id));
        }
    }

    // One transaction per task: the next one counts what this one has got.
    private void give(Long id) {
        tasks.lockOpen(id).ifPresent(task -> {
            String admin = tasks.findLeastBusy(id);
            tasks.assign(id, admin, admin == null ? null : LocalDateTime.now());
            log.info("Review task {}: {} -> {}", id, task.getAssigneeLogin(), admin);
        });
    }
}
