package com.socialpath.admin.review;

import com.socialpath.admin.log.ActionLog;
import org.bson.Document;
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
    private final ActionLog log;
    private final Clock clock;

    public ReviewService(TaskStore tasks, DecisionStore decisions, SiteData site, ActionLog log, Clock clock) {
        this.tasks = tasks;
        this.log = log;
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
        tasks.close(taskId, decision.status(), decision == Decision.DISMISS ? "DISMISSED" : "ACTION_TAKEN");
        Reason reason = tasks.mainReason(taskId);
        if (decision == Decision.DISMISS) {
            log.action(admin, "DISMISS", about(task.userLogin(), taskId, reason).append("post", task.publicationId()));
            return;
        }
        if (task.publicationId() != null) {
            delete(admin, task.publicationId(), taskId, reason);
        }
        if (decision == Decision.BLOCK) {
            block(admin, task.userLogin(), period, taskId, reason);
        }
    }

    /**
     * Deletes a post or comment nobody has reported, or not to this
     * administrator; tasks about it close by themselves. It can be put back
     * for a while.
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
            decisions.deletePost(admin, post, task, reason);
            // Without the text: the log is kept for good, and the post is not.
            log.action(admin, "DELETE_POST", about(post.author(), task, reason).append("post", id)
                    .append("place", post.place()).append("files", post.media().size()));
        });
    }

    /**
     * Puts a deleted post back without an appeal: an administrator, the same
     * or another, has noticed the mistake.
     * @param admin the administrator
     * @param login whose post it is
     * @param decision the decision it was deleted with
     * @return whether it is back; not when the post it answered or its group is gone
     */
    @Transactional
    public boolean restorePost(String admin, String login, long decision) {
        boolean theirs = decisions.about(require(login).login()).stream()
                .anyMatch(each -> each.id() == decision && each.isRestorable());
        if (!theirs) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        boolean restored = !decisions.restorePosts(List.of(decision)).isEmpty();
        if (restored) {
            log.action(admin, "RESTORE_POST", new Document("user", login).append("decision", decision));
        }
        return restored;
    }

    private static Document about(String user, Long task, Reason reason) {
        return new Document("user", user).append("task", task).append("reason", reason.name());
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
        log.action(admin, "BLOCK", about(user.login(), task, reason).append("period", period.name()));
    }

    /**
     * Lifts a user's blocks without saying whether they were mistaken.
     * @param admin the administrator
     * @param login the user
     */
    @Transactional
    public void unblock(String admin, String login) {
        Person user = require(login);
        decisions.liftBlocks(user.login());
        log.action(admin, "UNBLOCK", new Document("user", user.login()));
    }

    private Person require(String login) {
        return site.person(login).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
