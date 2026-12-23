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
                tasks.reportsOf(task.id()), tasks.mainReason(task.id()), recordOf(task.userLogin()))).toList();
    }

    /**
     * How often a user has been punished, to be seen before deciding about them again.
     * @param login the user
     * @return the record
     */
    public UserRecord recordOf(String login) {
        return UserRecord.of(decisions.about(login), LocalDateTime.now(clock));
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
     * @param deletion why the post is deleted, needed only for a task about one
     * @param period how long to block for, needed only for that
     * @param block why the user is blocked, needed only for that
     */
    @Transactional
    public void decide(String admin, long taskId, Decision decision, Grounds deletion, BlockPeriod period, Grounds block) {
        TaskStore.Task task = tasks.lockOpen(taskId).filter(open -> admin.equals(open.assigneeLogin()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The task is no longer yours"));
        if (task.isGone()) {
            return;
        }
        if (decision == Decision.DELETE && task.publicationId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "There is no post to delete");
        }
        tasks.close(taskId, decision.status(), decision == Decision.DISMISS ? "DISMISSED" : "ACTION_TAKEN");
        if (decision == Decision.DISMISS) {
            log.action(admin, "DISMISS", new Document("user", task.userLogin()).append("task", taskId)
                    .append("post", task.publicationId()));
            return;
        }
        if (task.publicationId() != null) {
            // With a block as well: a decision of its own, which can be appealed against by itself.
            delete(admin, task.publicationId(), taskId, required(deletion));
        }
        if (decision == Decision.BLOCK) {
            block(admin, task.userLogin(), period, taskId, required(block));
        }
    }

    /**
     * Deletes a post or comment nobody has reported, or not to this
     * administrator; tasks about it close by themselves. It can be put back
     * for a while.
     * @param admin the administrator
     * @param id the post
     * @param grounds why
     */
    @Transactional
    public void deletePost(String admin, long id, Grounds grounds) {
        delete(admin, id, null, grounds);
    }

    private void delete(String admin, long id, Long task, Grounds grounds) {
        site.post(id).ifPresent(post -> {
            decisions.deletePost(admin, post, task, grounds);
            // Without the text: the log is kept for good, and the post is not.
            log.action(admin, "DELETE_POST", about(post.author(), task, grounds).append("post", id)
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
                .anyMatch(each -> each.id() == decision && !each.isBlock() && each.isRestorable());
        if (!theirs) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        boolean restored = !decisions.restorePosts(List.of(decision)).isEmpty();
        if (restored) {
            log.action(admin, "RESTORE_POST", new Document("user", login).append("decision", decision));
        }
        return restored;
    }

    private static Document about(String user, Long task, Grounds grounds) {
        return new Document("user", user).append("task", task).append("reason", grounds.reason())
                .append("note", grounds.note());
    }

    private static Grounds required(Grounds grounds) {
        if (grounds == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A decision needs a reason");
        }
        return grounds;
    }

    /**
     * Blocks a user. If they are blocked already, the longer block counts. A
     * block without an end also deletes everything they have written.
     * @param admin the administrator
     * @param login the user
     * @param period for how long
     * @param grounds why
     */
    @Transactional
    public void block(String admin, String login, BlockPeriod period, Grounds grounds) {
        block(admin, login, period, null, grounds);
    }

    private void block(String admin, String login, BlockPeriod period, Long task, Grounds grounds) {
        Person user = require(login);
        if (period == null || user.login().equals(admin)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        decisions.addBlock(admin, user.login(), task, grounds, period.from(LocalDateTime.now(clock)));
        if (period == BlockPeriod.FOREVER) {
            tasks.closeAbout(user.login());
        }
        log.action(admin, "BLOCK", about(user.login(), task, grounds).append("period", period.name()));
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
