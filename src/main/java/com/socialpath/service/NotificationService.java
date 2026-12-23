package com.socialpath.service;

import com.socialpath.dto.response.NotificationView;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

/** What the bell shows. The admin server writes it, the site only marks it as read. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int SHOWN = 50;
    private static final Map<String, String> TEXTS = Map.ofEntries(
            Map.entry("POST_DELETED", "Your post or comment was deleted by an administrator"),
            Map.entry("POST_RESTORED", "Your post or comment was restored"),
            Map.entry("BLOCKED", "Your account was blocked"),
            Map.entry("UNBLOCKED", "The block of your account was lifted"),
            Map.entry("APPEAL_REJECTED", "Your appeal was rejected: the decision was right"),
            Map.entry("APPEAL_ACCEPTED", "Your appeal was accepted: the decision was mistaken"),
            Map.entry("APPEAL_CLOSED", "Your appeal was closed without an answer: there is nowhere to restore the comment to"),
            Map.entry("FOUND_MISTAKEN", "One more decision about you was found mistaken"),
            Map.entry("REPORT_CLOSED", "Your report was considered"));

    private final JdbcTemplate jdbc;

    /**
     * The latest notifications of a user.
     * @param login the user
     * @return the notifications, newest first
     */
    public List<NotificationView> of(String login) {
        return jdbc.query("""
                SELECT n.id, n.kind, n.created_at, n.read_at, n.decision_id, n.report_id, d.post_text, r.outcome,
                    n.kind = 'POST_DELETED' AND d.lifted_at IS NULL AND d.overturned_by IS NULL AND d.moot_at IS NULL
                        AND d.closed_with IS NULL
                        AND NOT EXISTS (SELECT 1 FROM appeals a WHERE a.decision_id = d.id
                            AND (a.status = 'OPEN' OR a.instance = 3)) AS appealable
                FROM notifications n
                LEFT JOIN decisions d ON d.id = n.decision_id LEFT JOIN reports r ON r.id = n.report_id
                WHERE n.user_login = ? ORDER BY n.id DESC LIMIT ?
                """, (row, number) -> new NotificationView(row.getLong("id"),
                TEXTS.getOrDefault(row.getString("kind"), "Something has changed"),
                row.getString("outcome") == null ? row.getString("post_text") : ReportService.stateOf(row.getString("outcome")),
                row.getObject("created_at", LocalDateTime.class), row.getObject("read_at") == null,
                row.getObject("decision_id", Long.class), row.getObject("report_id", Long.class),
                row.getBoolean("appealable")), login, SHOWN);
    }

    public int unread(String login) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_login = ? AND read_at IS NULL",
                Integer.class, login);
        return count == null ? 0 : count;
    }

    /**
     * Marks as read what the user has been shown.
     * @param login the user
     * @param latest the newest notification shown; one that came later stays unread
     */
    @Transactional
    public void markRead(String login, long latest) {
        jdbc.update("UPDATE notifications SET read_at = ? WHERE user_login = ? AND id <= ? AND read_at IS NULL",
                LocalDateTime.now(ZoneOffset.UTC), login, latest);
    }
}
