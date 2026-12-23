package com.socialpath.admin.review;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Decisions about users and the appeals against them. An administrator is
 * eligible for an appeal while they are active, unless it is their own, or
 * the decision is theirs, or they were among those who reported the case.
 */
@Repository
public class DecisionStore {

    private static final String ELIGIBLE = """
             a.active AND a.login <> d.user_login AND NOT (d.admin_login <=> a.login) AND NOT EXISTS (
                SELECT 1 FROM reports r WHERE r.task_id = d.task_id AND r.reporter_login = a.login)
            """;
    private static final String DECISIONS = """
            SELECT d.*, p.text AS appeal, p.conclusion FROM decisions d LEFT JOIN appeals p ON p.decision_id = d.id
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    /**
     * An open appeal as it is stored.
     * @param id the appeal
     * @param decisionId the decision
     * @param userLogin who appeals
     * @param assigneeLogin whose it is, or null
     * @param taskId the case, or null
     * @param text the words of the appeal
     * @param createdAt when
     */
    record Appeal(long id, long decisionId, String userLogin, String assigneeLogin, Long taskId, String text,
                  LocalDateTime createdAt) {
    }

    public DecisionStore(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    void addDeletion(String admin, String user, Long task, Reason reason, String text) {
        jdbc.sql("""
                INSERT INTO decisions (kind, user_login, admin_login, task_id, reason, post_text, made_at)
                VALUES ('DELETE_POST', ?, ?, ?, ?, ?, ?)
                """).params(user, admin, task, reason.name(), text, now()).update();
    }

    void addBlock(String admin, String user, Long task, Reason reason, LocalDateTime until) {
        jdbc.sql("""
                INSERT INTO decisions (kind, user_login, admin_login, task_id, reason, made_at, blocked_until)
                VALUES ('BLOCK', ?, ?, ?, ?, ?, ?)
                """).params(user, admin, task, reason.name(), now(), until).update();
        applyBlocks(user);
    }

    /**
     * Lifts every block a user has. Appeals against them stay: whether the
     * blocks were right is another question.
     * @param user the user
     */
    void liftBlocks(String user) {
        jdbc.sql("""
                UPDATE decisions SET lifted_at = ? WHERE user_login = ? AND kind = 'BLOCK' AND lifted_at IS NULL
                    AND (blocked_until IS NULL OR blocked_until > ?)
                """).params(now(), user, now()).update();
        applyBlocks(user);
    }

    /**
     * Declares a decision mistaken. A block that is still on is lifted; one
     * that is over, or a deleted post, cannot be made good.
     * @param decision the decision
     * @param user whom it is about; a decision about somebody else is left alone
     * @param appeal the appeal that showed it
     */
    void overturn(long decision, String user, long appeal) {
        // The condition of the block is read before the row is changed.
        jdbc.sql("""
                UPDATE decisions SET overturned_by = ?,
                    lifted_at = IF(kind = 'BLOCK' AND lifted_at IS NULL
                        AND (blocked_until IS NULL OR blocked_until > ?), ?, lifted_at)
                WHERE id = ? AND user_login = ? AND overturned_by IS NULL
                """).params(appeal, now(), now(), decision, user).update();
        applyBlocks(user);
    }

    // The site knows only the end of the longest block; the year 9999 stands for one without an end.
    private void applyBlocks(String user) {
        jdbc.sql("""
                UPDATE users SET ban = (
                    SELECT MAX(COALESCE(blocked_until, '9999-12-31')) FROM decisions
                    WHERE user_login = ? AND kind = 'BLOCK' AND lifted_at IS NULL
                        AND (blocked_until IS NULL OR blocked_until > ?))
                WHERE login = ?
                """).params(user, now(), user).update();
    }

    /**
     * Every decision about a user.
     * @param user the login
     * @return the decisions, newest first
     */
    public List<DecisionView> about(String user) {
        return jdbc.sql(DECISIONS + "WHERE d.user_login = ? ORDER BY d.id DESC").param(user)
                .query((row, number) -> read(row)).list();
    }

    private DecisionView read(ResultSet row) throws SQLException {
        LocalDateTime until = time(row, "blocked_until");
        return new DecisionView(row.getLong("id"), row.getString("kind"), row.getString("admin_login"),
                row.getObject("task_id", Long.class), Reason.valueOf(row.getString("reason")), row.getString("post_text"),
                time(row, "made_at"), until, time(row, "lifted_at"), row.getObject("overturned_by") != null,
                row.getString("appeal"), row.getString("conclusion"), until != null && !until.isAfter(now()));
    }

    private static LocalDateTime time(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class);
    }

    // ---------- appeals ----------

    /**
     * Finds the open appeals to be given to somebody else, like the tasks.
     * @return the appeals, oldest first
     */
    List<Long> misplaced() {
        return jdbc.sql("""
                SELECT p.id FROM appeals p JOIN decisions d ON d.id = p.decision_id WHERE p.status = 'OPEN' AND (
                    p.assignee_login IS NULL AND EXISTS (SELECT 1 FROM site_admins a WHERE %1$s)
                    OR p.assignee_login IS NOT NULL AND NOT EXISTS (
                        SELECT 1 FROM site_admins a WHERE a.login = p.assignee_login AND %1$s))
                ORDER BY p.id
                """.formatted(ELIGIBLE)).query(Long.class).list();
    }

    Optional<Appeal> lockOpen(long id) {
        return jdbc.sql(appeals("p.id = ? AND p.status = 'OPEN' FOR UPDATE OF p")).param(id).query(Appeal.class)
                .optional();
    }

    List<Appeal> openOf(String admin, int limit) {
        return jdbc.sql(appeals("p.assignee_login = ? AND p.status = 'OPEN' ORDER BY p.id LIMIT ?"))
                .params(admin, limit).query(Appeal.class).list();
    }

    private static String appeals(String condition) {
        return """
                SELECT p.id, p.decision_id, d.user_login, p.assignee_login, d.task_id, p.text, p.created_at
                FROM appeals p JOIN decisions d ON d.id = p.decision_id WHERE\s""" + condition;
    }

    long countOpenOf(String admin) {
        return jdbc.sql("SELECT COUNT(*) FROM appeals WHERE assignee_login = ? AND status = 'OPEN'").param(admin)
                .query(Long.class).single();
    }

    String leastBusy(long appeal) {
        return jdbc.sql("""
                SELECT a.login FROM site_admins a
                JOIN appeals p ON p.id = ? JOIN decisions d ON d.id = p.decision_id
                LEFT JOIN appeals mine ON mine.assignee_login = a.login AND mine.status = 'OPEN'
                WHERE %s
                GROUP BY a.login ORDER BY COUNT(mine.id), RAND() LIMIT 1
                """.formatted(ELIGIBLE)).param(appeal).query(String.class).optional().orElse(null);
    }

    void assign(long appeal, String admin) {
        jdbc.sql("UPDATE appeals SET assignee_login = ?, assigned_at = ? WHERE id = ?")
                .params(admin, admin == null ? null : now(), appeal).update();
    }

    void close(long appeal, Verdict verdict, String conclusion) {
        jdbc.sql("UPDATE appeals SET status = ?, conclusion = ?, closed_at = ? WHERE id = ?")
                .params(verdict.name(), conclusion, now(), appeal).update();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
