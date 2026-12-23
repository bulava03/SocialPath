package com.socialpath.admin.review;

import com.socialpath.admin.review.NotificationStore.Kind;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Decisions about users and the appeals against them. An administrator is
 * eligible for an appeal while they are active, unless it is their own, or
 * the decision is theirs, they have answered an earlier appeal against it, or
 * they were among those who reported the case.
 */
@Repository
public class DecisionStore {

    private static final String ELIGIBLE = """
             a.active AND a.login <> d.user_login AND NOT (d.admin_login <=> a.login) AND NOT EXISTS (
                SELECT 1 FROM reports r WHERE r.task_id = d.task_id AND r.reporter_login = a.login)
             AND NOT EXISTS (
                SELECT 1 FROM appeals e WHERE e.decision_id = d.id AND e.id <> p.id AND e.assignee_login = a.login)
            """;
    private static final String DECISIONS = """
            SELECT d.*, EXISTS (SELECT 1 FROM deleted_publications x WHERE x.decision_id = d.id) AS kept FROM decisions d
            """;
    /** Whether three administrators have found a decision right, or the block it was closed with; %1$s stands for its table. */
    private static final String FINAL = """
            EXISTS (SELECT 1 FROM appeals f WHERE f.decision_id IN (%1$s.id, %1$s.closed_with) AND f.instance = 3 AND f.status = 'UPHELD')
            """;

    private final JdbcClient jdbc;
    private final SiteData site;
    private final NotificationStore notifications;
    private final Clock clock;
    private final Period kept;

    /**
     * An open appeal as it is stored.
     * @param id the appeal
     * @param decisionId the decision
     * @param userLogin who appeals
     * @param assigneeLogin whose it is, or null
     * @param taskId the case, or null
     * @param instance 2, or 3 for the last one
     * @param text the words of the appeal
     * @param createdAt when
     */
    record Appeal(long id, long decisionId, String userLogin, String assigneeLogin, Long taskId, int instance, String text,
                  LocalDateTime createdAt) {
    }

    /**
     * Creates the store.
     * @param jdbc the database
     * @param site the site's posts, for the files of deleted ones
     * @param notifications tells users about what is decided
     * @param clock the time, in UTC
     * @param kept how long a deleted post can be put back
     */
    public DecisionStore(JdbcClient jdbc, SiteData site, NotificationStore notifications, Clock clock,
                         @Value("${app.review.deleted-posts-kept}") Period kept) {
        this.jdbc = jdbc;
        this.site = site;
        this.notifications = notifications;
        this.clock = clock;
        this.kept = kept;
    }

    /**
     * Deletes a post or comment with all of its replies, and keeps them aside for a while.
     * @param admin who decided so
     * @param post the post
     * @param task the case, or null
     * @param grounds why
     */
    void deletePost(String admin, Post post, Long task, Grounds grounds) {
        KeyHolder decision = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO decisions (kind, user_login, admin_login, task_id, reason, note, post_text, made_at,
                    restorable_until, parent_ref)
                VALUES ('DELETE_POST', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(post.author(), admin, task, grounds.reason(), grounds.note(), post.text(), now(),
                        now().plus(kept), post.parentId())
                .update(decision);
        long id = Objects.requireNonNull(decision.getKey()).longValue();
        jdbc.sql("CALL archive_thread(?, ?)").params(post.id(), id).update();
        notifications.aboutDecision(post.author(), Kind.POST_DELETED, id);
    }

    /**
     * Puts deleted posts back where they were. What cannot be put back,
     * because the post it answered or its group is gone, stays deleted.
     * @param wanted the decisions they were deleted with; others are ignored
     * @return the decisions whose posts are back
     */
    List<Long> restorePosts(Collection<Long> wanted) {
        // A post before the comments under it, which may have been deleted by decisions of their own.
        List<Long> kept = jdbc.sql("""
                SELECT x.decision_id FROM deleted_publications x JOIN decisions d ON d.id = x.decision_id
                WHERE x.decision_id IN (:wanted) AND d.kind = 'DELETE_POST' AND d.moot_at IS NULL
                GROUP BY x.decision_id ORDER BY MIN(x.id)
                """).param("wanted", wanted).query(Long.class).list();
        List<Long> restored = kept.stream().filter(this::restorePost).toList();
        restoreUnblocked();
        return restored;
    }

    /** Puts back what people unblocked meanwhile had written under a post, now that it is there again. */
    private void restoreUnblocked() {
        jdbc.sql("""
                SELECT DISTINCT d.id FROM decisions d JOIN deleted_publications x ON x.decision_id = d.id
                JOIN publications above ON above.id = x.parent_id
                WHERE d.kind = 'BLOCK' AND d.lifted_at IS NOT NULL
                """).query(Long.class).list()
                .forEach(block -> jdbc.sql("CALL restore_thread(?)").param(block).query(Boolean.class).single());
    }

    private boolean restorePost(long decision) {
        if (!jdbc.sql("CALL restore_thread(?)").param(decision).query(Boolean.class).single()) {
            return false;
        }
        jdbc.sql("UPDATE decisions SET lifted_at = ? WHERE id = ?").params(now(), decision).update();
        String author = jdbc.sql("SELECT user_login FROM decisions WHERE id = ?").param(decision).query(String.class).single();
        notifications.aboutDecision(author, Kind.POST_RESTORED, decision);
        return true;
    }

    /**
     * Finds the posts that have been kept long enough. While somebody appeals
     * against the deletion, the post waits for the answer.
     * @return the decisions they were deleted with
     */
    List<Long> expiredPosts() {
        return jdbc.sql("""
                SELECT d.id FROM decisions d WHERE d.restorable_until <= ?
                    AND EXISTS (SELECT 1 FROM deleted_publications x WHERE x.decision_id = d.id)
                    AND NOT EXISTS (
                        SELECT 1 FROM appeals p WHERE p.decision_id IN (d.id, d.closed_with) AND p.status = 'OPEN')
                """).param(now()).query(Long.class).list();
    }

    /**
     * Deletes a kept post and its files for good. Its text stays with the decision.
     * @param decision the decision it was deleted with
     */
    void purgePost(long decision) {
        jdbc.sql("CALL purge_thread(?)").param(decision).update();
    }

    /**
     * Finds the decisions whose post is not kept any more, and which cannot
     * be appealed against either, being final, overturned or about nothing:
     * nobody needs the text now.
     * @return the decisions
     */
    List<Long> settled() {
        return jdbc.sql("""
                SELECT d.id FROM decisions d
                WHERE d.kind = 'DELETE_POST' AND d.post_text IS NOT NULL AND d.lifted_at IS NULL
                    AND (d.overturned_by IS NOT NULL OR d.moot_at IS NOT NULL OR %s)
                    AND NOT EXISTS (SELECT 1 FROM appeals p WHERE p.decision_id = d.id AND p.status = 'OPEN')
                    AND NOT EXISTS (SELECT 1 FROM deleted_publications x WHERE x.decision_id = d.id)
                """.formatted(FINAL.formatted("d"))).query(Long.class).list();
    }

    void forgetText(long decision) {
        jdbc.sql("CALL forget_post(?)").param(decision).update();
    }

    /**
     * A decision that is about nothing any more.
     * @param id the decision
     * @param userLogin whose comment it was
     * @param appealId its open appeal, or null
     * @param reason PARENT_GONE, PARENT_EXPIRED or PARENT_FINAL
     */
    record Moot(long id, String userLogin, Long appealId, String reason) {
    }

    /**
     * Finds the deleted comments that have lost their place for good: what
     * they answered has been deleted by its author, or stays deleted by a
     * final decision, or is itself under something of the kind.
     * @return the decisions they were deleted with
     */
    List<Moot> moot() {
        return jdbc.sql("""
                SELECT d.id, d.user_login, p.id AS appeal_id,
                    CASE WHEN above.id IS NULL THEN 'PARENT_GONE' ELSE COALESCE(above.moot_reason, 'PARENT_FINAL') END AS reason
                FROM decisions d
                LEFT JOIN appeals p ON p.decision_id = d.id AND p.status = 'OPEN'
                LEFT JOIN deleted_publications x ON x.id = d.parent_ref
                LEFT JOIN decisions above ON above.id = x.decision_id
                WHERE d.kind = 'DELETE_POST' AND d.moot_at IS NULL AND d.lifted_at IS NULL AND d.parent_ref IS NOT NULL
                    AND NOT EXISTS (SELECT 1 FROM publications y WHERE y.id = d.parent_ref)
                    AND (above.id IS NULL OR above.moot_at IS NOT NULL OR above.overturned_by IS NULL AND %s)
                """.formatted(FINAL.formatted("above"))).query(Moot.class).list();
    }

    /**
     * Finds the deleted comments under a post that is about to be deleted for good.
     * @param decision the decision the post was deleted with
     * @return the decisions the comments were deleted with
     */
    List<Moot> under(long decision) {
        return jdbc.sql("""
                SELECT d.id, d.user_login, p.id AS appeal_id, 'PARENT_EXPIRED' AS reason FROM decisions d
                JOIN deleted_publications x ON x.id = d.parent_ref AND x.decision_id = ?
                LEFT JOIN appeals p ON p.decision_id = d.id AND p.status = 'OPEN'
                WHERE d.kind = 'DELETE_POST' AND d.moot_at IS NULL AND d.lifted_at IS NULL
                """).param(decision).query(Moot.class).list();
    }

    /**
     * Closes a decision that is about nothing any more, and its appeal without
     * an answer. What was kept is deleted when its time comes, like everything else.
     * @param decision the decision
     */
    void closeMoot(Moot decision) {
        jdbc.sql("UPDATE decisions SET moot_at = ?, moot_reason = ? WHERE id = ?")
                .params(now(), decision.reason(), decision.id()).update();
        jdbc.sql("UPDATE appeals SET status = 'CLOSED', closed_at = ? WHERE decision_id = ? AND status = 'OPEN'")
                .params(now(), decision.id()).update();
        if (decision.appealId() != null) {
            notifications.aboutDecision(decision.userLogin(), Kind.APPEAL_CLOSED, decision.id());
        }
    }

    /**
     * Blocks a user. A block without an end also takes everything they have
     * written off the site, and closes what they could still appeal against:
     * from then on only the block itself can be.
     * @param admin who decided so
     * @param user the user
     * @param task the case, or null
     * @param grounds why
     * @param until the end, or null for none
     */
    void addBlock(String admin, String user, Long task, Grounds grounds, LocalDateTime until) {
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO decisions (kind, user_login, admin_login, task_id, reason, note, made_at, blocked_until,
                    restorable_until)
                VALUES ('BLOCK', ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(user, admin, task, grounds.reason(), grounds.note(), now(), until,
                        until == null ? now().plus(kept) : null).update(key);
        long block = Objects.requireNonNull(key.getKey()).longValue();
        if (until == null) {
            jdbc.sql("CALL archive_author(?, ?)").params(user, block).update();
            // Another block without an end that is still on has to be appealed against as well.
            jdbc.sql("""
                    UPDATE decisions SET closed_with = ?
                    WHERE user_login = ? AND id <> ? AND closed_with IS NULL AND overturned_by IS NULL
                        AND NOT (kind = 'BLOCK' AND blocked_until IS NULL AND lifted_at IS NULL)
                    """).params(block, user, block).update();
            jdbc.sql("""
                    UPDATE appeals p JOIN decisions d ON d.id = p.decision_id SET p.status = 'CLOSED', p.closed_at = ?
                    WHERE d.closed_with = ? AND p.status = 'OPEN'
                    """).params(now(), block).update();
        }
        applyBlocks(user);
        notifications.aboutDecision(user, Kind.BLOCKED, block);
    }

    /**
     * Undoes what came with a block without an end: the posts return, and the
     * closed decisions can be appealed against as before. An appeal that was
     * being considered is considered again.
     * @param user the user
     */
    private void undoPermanentBlocks(String user) {
        boolean another = jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM decisions
                    WHERE user_login = ? AND kind = 'BLOCK' AND blocked_until IS NULL AND lifted_at IS NULL)
                """).param(user).query(Boolean.class).single();
        if (another) {
            // As long as one is in force, everything stays as it is; lifting that one comes back to this.
            return;
        }
        List<Long> lifted = jdbc.sql("""
                SELECT id FROM decisions
                WHERE user_login = ? AND kind = 'BLOCK' AND blocked_until IS NULL AND lifted_at IS NOT NULL
                """).param(user).query(Long.class).list();
        for (Long block : lifted) {
            jdbc.sql("CALL restore_thread(?)").param(block).query(Boolean.class).single();
            jdbc.sql("""
                    UPDATE appeals p JOIN decisions d ON d.id = p.decision_id
                    SET p.status = 'OPEN', p.closed_at = NULL, p.assignee_login = NULL, p.assigned_at = NULL
                    WHERE d.closed_with = ? AND p.status = 'CLOSED' AND d.moot_at IS NULL
                    """).param(block).update();
            jdbc.sql("UPDATE decisions SET closed_with = NULL WHERE closed_with = ?").param(block).update();
        }
    }

    /**
     * Lifts every block a user has. Appeals against them stay: whether the
     * blocks were right is another question.
     * @param user the user
     */
    void liftBlocks(String user) {
        int lifted = jdbc.sql("""
                UPDATE decisions SET lifted_at = ? WHERE user_login = ? AND kind = 'BLOCK' AND lifted_at IS NULL
                    AND (blocked_until IS NULL OR blocked_until > ?)
                """).params(now(), user, now()).update();
        undoPermanentBlocks(user);
        applyBlocks(user);
        if (lifted > 0) {
            notifications.aboutDecision(user, Kind.UNBLOCKED, null);
        }
    }

    /**
     * Declares a decision mistaken. A block that is still on is lifted;
     * posts are put back separately ({@link #restorePosts}).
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
        undoPermanentBlocks(user);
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
        List<DecisionView.Instance> appeals = instancesOf(row.getLong("id"));
        Long closedWith = row.getObject("closed_with", Long.class);
        boolean restorable = row.getBoolean("kept") && closedWith == null && row.getObject("moot_at") == null
                && appeals.stream().noneMatch(DecisionView.Instance::isLastWord);
        return new DecisionView(row.getLong("id"), row.getString("kind"), row.getString("admin_login"),
                row.getObject("task_id", Long.class), new Grounds(row.getString("reason"), row.getString("note")).inWords("BLOCK".equals(row.getString("kind"))),
                row.getString("post_text"),
                time(row, "made_at"), until, time(row, "lifted_at"), row.getObject("overturned_by") != null,
                appeals, until != null && !until.isAfter(now()),
                restorable ? time(row, "restorable_until") : null, closedWith, row.getObject("moot_at") != null, site.deletedMedia(row.getLong("id")));
    }

    private List<DecisionView.Instance> instancesOf(long decision) {
        return jdbc.sql("""
                SELECT instance AS number, assignee_login AS admin, text, status, conclusion FROM appeals
                WHERE decision_id = ? ORDER BY instance
                """).param(decision).query(DecisionView.Instance.class).list();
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
                SELECT p.id, p.decision_id, d.user_login, p.assignee_login, d.task_id, p.instance, p.text,
                    p.created_at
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
