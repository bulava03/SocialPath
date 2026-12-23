package com.socialpath.admin.review;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Turns reports into tasks and gives tasks and appeals to administrators:
 * each to the one with the fewest open ones. It runs every few seconds, as neither the site,
 * which writes reports, nor the superadmin's program, which removes
 * administrators, knows of this server; the tasks of a removed one are simply
 * found without a valid owner in the next round.
 */
@Component
public class TaskDistributor {

    private final TaskStore tasks;
    private final DecisionStore decisions;
    private final TransactionTemplate transaction;

    public TaskDistributor(TaskStore tasks, DecisionStore decisions, TransactionTemplate transaction) {
        this.tasks = tasks;
        this.decisions = decisions;
        this.transaction = transaction;
    }

    /** One round. */
    @Scheduled(fixedDelayString = "${app.review.distribution-delay}")
    public void distribute() {
        for (TaskStore.NewReport report : tasks.newReports()) {
            try {
                transaction.executeWithoutResult(status -> tasks.take(report));
            } catch (DataIntegrityViolationException e) {
                // The post was deleted at this very moment: next time the report is no longer new.
                continue;
            }
        }
        tasks.closeGone();
        for (Long id : tasks.misplaced()) {
            transaction.executeWithoutResult(status -> give(id));
        }
        for (Long id : decisions.misplaced()) {
            transaction.executeWithoutResult(status -> decisions.lockOpen(id)
                    .ifPresent(appeal -> decisions.assign(id, decisions.leastBusy(id))));
        }
    }

    // One transaction per task: the next one counts what this one has got.
    private void give(long id) {
        tasks.lockOpen(id).ifPresent(task -> tasks.assign(id, tasks.leastBusy(id)));
    }
}
