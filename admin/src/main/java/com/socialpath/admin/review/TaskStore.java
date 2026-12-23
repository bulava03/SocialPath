package com.socialpath.admin.review;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * The review tasks. An administrator is eligible for a task while they are
 * active, unless it is about themselves or they reported it.
 */
@Repository
public class TaskStore {

    /** Whether the administrator "a" may decide on the task "t". */
    private static final String ELIGIBLE = """
             a.active AND a.login <> t.user_login AND NOT EXISTS (
                SELECT 1 FROM reports r WHERE r.task_id = t.id AND r.reporter_login = a.login)
            """;
    /** Leaves out tasks about posts that have just been deleted. */
    private static final String OPEN_OF = """
            FROM review_tasks WHERE assignee_login = ? AND status = 'OPEN'
                AND (publication_id IS NOT NULL OR kind = 'USER')
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    /**
     * A task as it is stored.
     * @param id the task
     * @param kind PUBLICATION or USER
     * @param publicationId the post; null for a user, and once it is deleted
     * @param userLogin who it is about
     * @param assigneeLogin whose it is, or null
     */
    record Task(long id, String kind, Long publicationId, String userLogin, String assigneeLogin) {

        boolean isGone() {
            return "PUBLICATION".equals(kind) && publicationId == null;
        }
    }

    /**
     * A report nobody has looked at.
     * @param id the report
     * @param kind PUBLICATION or USER
     * @param publicationId the post, or null
     * @param userLogin who it is about
     */
    record NewReport(long id, String kind, Long publicationId, String userLogin) {
    }

    public TaskStore(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    List<NewReport> newReports() {
        return jdbc.sql("""
                SELECT id, kind, publication_id, user_login FROM reports
                WHERE task_id IS NULL AND (publication_id IS NOT NULL OR kind = 'USER') ORDER BY id
                """).query(NewReport.class).list();
    }

    /**
     * Adds a report to the open task about the same thing, or opens one.
     * @param report the report
     */
    void take(NewReport report) {
        jdbc.sql("""
                INSERT INTO review_tasks (kind, publication_id, user_login, created_at) VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE created_at = review_tasks.created_at
                """).params(report.kind(), report.publicationId(), report.userLogin(), now()).update();
        String key = report.publicationId() == null ? "open_user" : "open_publication";
        Object value = report.publicationId() == null ? report.userLogin() : report.publicationId();
        long task = jdbc.sql("SELECT id FROM review_tasks WHERE " + key + " = ? FOR UPDATE").param(value)
                .query(Long.class).single();
        jdbc.sql("UPDATE reports SET task_id = ? WHERE id = ?").params(task, report.id()).update();
    }

    /** Closes the tasks about posts that somebody has deleted meanwhile. */
    void closeGone() {
        jdbc.sql("""
                UPDATE review_tasks SET status = 'GONE', closed_at = ?
                WHERE status = 'OPEN' AND kind = 'PUBLICATION' AND publication_id IS NULL
                """).param(now()).update();
    }

    /**
     * Finds the open tasks to be given to somebody else: those whose
     * administrator has been removed or has reported the same thing since,
     * and those without one, as soon as there is anybody eligible.
     * @return the tasks, oldest first
     */
    List<Long> misplaced() {
        return jdbc.sql("""
                SELECT t.id FROM review_tasks t WHERE t.status = 'OPEN' AND (
                    t.assignee_login IS NULL AND EXISTS (SELECT 1 FROM site_admins a WHERE %1$s)
                    OR t.assignee_login IS NOT NULL AND NOT EXISTS (
                        SELECT 1 FROM site_admins a WHERE a.login = t.assignee_login AND %1$s))
                ORDER BY t.id
                """.formatted(ELIGIBLE)).query(Long.class).list();
    }

    /**
     * Locks an open task until the end of the transaction, so it cannot be
     * decided on and given to someone else at the same moment.
     * @param id the task
     * @return the task, or empty when it is closed or does not exist
     */
    Optional<Task> lockOpen(long id) {
        return jdbc.sql("""
                SELECT id, kind, publication_id, user_login, assignee_login FROM review_tasks
                WHERE id = ? AND status = 'OPEN' FOR UPDATE
                """).param(id).query(Task.class).optional();
    }

    /**
     * Picks who gets a task: the eligible administrator with the fewest open
     * ones, any of them when several have as few.
     * @param id the task
     * @return their login, or null when nobody is eligible
     */
    String leastBusy(long id) {
        return jdbc.sql("""
                SELECT a.login FROM site_admins a JOIN review_tasks t ON t.id = ?
                LEFT JOIN review_tasks mine ON mine.assignee_login = a.login AND mine.status = 'OPEN'
                WHERE %s
                GROUP BY a.login ORDER BY COUNT(mine.id), RAND() LIMIT 1
                """.formatted(ELIGIBLE)).param(id).query(String.class).optional().orElse(null);
    }

    void assign(long id, String admin) {
        jdbc.sql("UPDATE review_tasks SET assignee_login = ?, assigned_at = ? WHERE id = ?")
                .params(admin, admin == null ? null : now(), id).update();
    }

    void close(long id, String status) {
        jdbc.sql("UPDATE review_tasks SET status = ?, closed_at = ? WHERE id = ?").params(status, now(), id).update();
    }

    List<Task> openOf(String admin, int limit) {
        return jdbc.sql("SELECT id, kind, publication_id, user_login, assignee_login " + OPEN_OF + " ORDER BY id LIMIT ?")
                .params(admin, limit).query(Task.class).list();
    }

    long countOpenOf(String admin) {
        return jdbc.sql("SELECT COUNT(*) " + OPEN_OF).param(admin).query(Long.class).single();
    }

    List<TaskView.Reported> reportsOf(long task) {
        return jdbc.sql("SELECT reason, comment, created_at FROM reports WHERE task_id = ? ORDER BY id").param(task)
                .query((row, number) -> new TaskView.Reported(Reason.valueOf(row.getString("reason")).getLabel(),
                        row.getString("comment"), row.getObject("created_at", LocalDateTime.class))).list();
    }

    /**
     * Why a task was opened, for the decision made on it.
     * @param task the task
     * @return the reason most of the reports give, the first of them when there are several
     */
    Reason mainReason(long task) {
        return Reason.valueOf(jdbc.sql("""
                SELECT reason FROM reports WHERE task_id = ? GROUP BY reason ORDER BY COUNT(*) DESC, MIN(id) LIMIT 1
                """).param(task).query(String.class).single());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
