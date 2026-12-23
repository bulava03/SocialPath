package com.socialpath.admin.review;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** What administrators do: decide on tasks, delete posts and block users. */
@Service
public class ReviewService {

    private static final int TASKS_SHOWN = 20;

    private final TaskStore tasks;
    private final DecisionStore decisions;
    private final SiteData site;
    private final Clock clock;

    public ReviewService(TaskStore tasks, DecisionStore decisions, SiteData site, Clock clock) {
        this.tasks = tasks;
        this.decisions = decisions;
        this.site = site;
        this.clock = clock;
    }

    /**
     * The oldest open tasks of an administrator.
     * @param admin their login
     * @return up to 20 tasks
     */
    public List<TaskView> openTasks(String admin) {
        return tasks.openOf(admin, TASKS_SHOWN).stream().map(task -> new TaskView(task.id(),
                require(task.userLogin()),
                task.publicationId() == null ? null : site.post(task.publicationId()).orElse(null),
                tasks.reportsOf(task.id()))).toList();
    }

    public long countOpenTasks(String admin) {
        return tasks.countOpenOf(admin);
    }

    /**
     * Decides on a task and carries the decision out. Does nothing when the
     * post is already gone.
     * @param admin the administrator, who must have the task
     * @param taskId the task
     * @param decision the decision
     * @param period how long to block for, needed only for that
     */
    @Transactional
    public void decide(String admin, long taskId, Decision decision, BlockPeriod period) {
        TaskStore.Task task = tasks.lockOpen(taskId).filter(open -> admin.equals(open.assigneeLogin()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The task is no longer yours"));
        if (task.isGone()) {
            return;
        }
        if (decision == Decision.DELETE && task.publicationId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "There is no post to delete");
        }
        tasks.close(taskId, decision.status());
        if (decision == Decision.DISMISS) {
            return;
        }
        Reason reason = tasks.mainReason(taskId);
        if (task.publicationId() != null) {
            delete(admin, task.publicationId(), taskId, reason);
        }
        if (decision == Decision.BLOCK) {
            block(admin, task.userLogin(), period, taskId, reason);
        }
    }

    /**
     * Deletes a post or comment nobody has reported, or not to this
     * administrator; tasks about it close by themselves.
     * @param admin the administrator
     * @param id the post
     * @param reason why
     */
    @Transactional
    public void deletePost(String admin, long id, Reason reason) {
        delete(admin, id, null, reason);
    }

    private void delete(String admin, long id, Long task, Reason reason) {
        site.post(id).ifPresent(post -> {
            decisions.addDeletion(admin, post.author(), task, reason, post.text());
            site.deletePost(id);
        });
    }

    /**
     * Blocks a user. If they are blocked already, the longer block counts.
     * @param admin the administrator
     * @param login the user
     * @param period for how long
     * @param reason why
     */
    @Transactional
    public void block(String admin, String login, BlockPeriod period, Reason reason) {
        block(admin, login, period, null, reason);
    }

    private void block(String admin, String login, BlockPeriod period, Long task, Reason reason) {
        Person user = require(login);
        if (period == null || user.login().equals(admin)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        decisions.addBlock(admin, user.login(), task, reason, period.from(LocalDateTime.now(clock)));
    }

    /**
     * Lifts a user's blocks without saying whether they were mistaken.
     * @param admin the administrator
     * @param login the user
     */
    @Transactional
    public void unblock(String admin, String login) {
        decisions.liftBlocks(require(login).login());
    }

    private Person require(String login) {
        return site.person(login).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
