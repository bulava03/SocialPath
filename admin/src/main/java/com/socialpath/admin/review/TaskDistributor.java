package com.socialpath.admin.review;

import com.socialpath.admin.log.ActionLog;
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
    private final ActionLog log;
    private final TransactionTemplate transaction;

    public TaskDistributor(TaskStore tasks, DecisionStore decisions, ActionLog log,
                           TransactionTemplate transaction) {
        this.log = log;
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
        tasks.reportsOfGonePosts().forEach(report ->
                transaction.executeWithoutResult(status -> tasks.closeReport(report.id(), report.outcome())));
        for (Long id : tasks.gone()) {
            transaction.executeWithoutResult(status -> tasks.lockOpen(id).ifPresent(task -> {
                tasks.close(id, "GONE", "POST_GONE");
                log.closed("task", id, task.userLogin(), "POST_GONE");
            }));
        }
        for (Long id : tasks.misplaced()) {
            transaction.executeWithoutResult(status -> give(id));
        }
        for (Long id : decisions.misplaced()) {
            transaction.executeWithoutResult(status -> giveAppeal(id));
        }
    }

    // One transaction per task: the next one counts what this one has got.
    private void give(long id) {
        tasks.lockOpen(id).ifPresent(task -> {
            String admin = tasks.leastBusy(id);
            tasks.assign(id, admin);
            log.assignment("task", id, task.userLogin(), task.assigneeLogin(), admin);
        });
    }

    private void giveAppeal(long id) {
        decisions.lockOpen(id).ifPresent(appeal -> {
            String admin = decisions.leastBusy(id);
            decisions.assign(id, admin);
            log.assignment("appeal", id, appeal.userLogin(), appeal.assigneeLogin(), admin);
        });
    }
}
