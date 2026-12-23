package com.socialpath.service;

import com.socialpath.dto.response.DecisionView;
import com.socialpath.entity.ReportReason;
import com.socialpath.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * What administrators have decided about a user, and the user's appeals.
 * Decisions are made on the admin server; the site shows them and takes
 * appeals, also against blocks that are over.
 */
@Service
@RequiredArgsConstructor
public class DecisionService {

    private static final int APPEAL_LENGTH = 1000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);

    private final JdbcTemplate jdbc;

    /**
     * All decisions about a user.
     * @param login the user
     * @return the decisions, newest first
     */
    public List<DecisionView> about(String login) {
        // The answer is that of the user's own appeal, or of the one that overturned this decision along with its own.
        return jdbc.query("""
                SELECT d.id, d.kind, d.reason, d.post_text, d.made_at, d.blocked_until, d.lifted_at, d.restorable_until, d.moot_at,
                    a.text AS appeal,
                    d.overturned_by IS NOT NULL AS mistaken, COALESCE(a.conclusion, o.conclusion) AS conclusion
                FROM decisions d
                LEFT JOIN appeals a ON a.decision_id = d.id
                LEFT JOIN appeals o ON o.id = d.overturned_by
                WHERE d.user_login = ? ORDER BY d.id DESC
                """, (row, number) -> new DecisionView(row.getLong("id"), title(row),
                ReportReason.valueOf(row.getString("reason")).getLabel(), row.getString("post_text"),
                time(row, "made_at"), row.getString("appeal"), row.getBoolean("mistaken"),
                row.getString("conclusion"), restorableUntil(row),
                row.getString("moot_at") != null), login);
    }

    private static LocalDateTime restorableUntil(ResultSet row) throws SQLException {
        LocalDateTime until = time(row, "restorable_until");
        boolean possible = until != null && until.isAfter(LocalDateTime.now(ZoneOffset.UTC))
                && row.getString("moot_at") == null && row.getString("lifted_at") == null && !row.getBoolean("mistaken");
        return possible ? until : null;
    }

    private static String title(ResultSet row) throws SQLException {
        LocalDateTime lifted = time(row, "lifted_at");
        if (row.getString("kind").equals("DELETE_POST")) {
            return lifted == null ? "Your post was deleted"
                    : "Your post was deleted, and restored on " + TIME.format(lifted) + " (UTC)";
        }
        LocalDateTime until = time(row, "blocked_until");
        if (lifted != null) {
            return "Your account was blocked, the block was lifted on " + TIME.format(lifted) + " (UTC)";
        }
        if (until == null) {
            return "Your account is blocked";
        }
        boolean over = !until.isAfter(LocalDateTime.now(ZoneOffset.UTC));
        return "Your account " + (over ? "was" : "is") + " blocked until " + TIME.format(until) + " (UTC)";
    }

    private static LocalDateTime time(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class);
    }

    public boolean anyAbout(String login) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM decisions WHERE user_login = ?)",
                Boolean.class, login));
    }

    /**
     * Takes an appeal against one decision; there can be only one.
     * @param login the user the decision is about
     * @param decision the decision
     * @param text why it is wrong
     */
    @Transactional
    public void appeal(String login, long decision, String text) {
        String words = text == null ? "" : text.strip();
        if (words.isEmpty()) {
            throw new IllegalArgumentException("Explain why the decision is wrong.");
        }
        if (words.length() > APPEAL_LENGTH) {
            throw new IllegalArgumentException("The appeal is too long: up to 1000 characters.");
        }
        Integer own = jdbc.queryForObject("SELECT COUNT(*) FROM decisions WHERE id = ? AND user_login = ?", Integer.class,
                decision, login);
        if (own == null || own == 0) {
            throw new ResourceNotFoundException("Decision not found: " + decision);
        }
        Integer moot = jdbc.queryForObject("SELECT COUNT(*) FROM decisions WHERE id = ? AND moot_at IS NOT NULL",
                Integer.class, decision);
        if (moot != null && moot > 0) {
            throw new IllegalArgumentException("What your comment was under has been deleted: there is nothing to appeal for.");
        }
        int added = jdbc.update("INSERT IGNORE INTO appeals (decision_id, text, created_at) VALUES (?, ?, ?)", decision,
                words, LocalDateTime.now(ZoneOffset.UTC));
        if (added == 0) {
            throw new IllegalArgumentException("You have already appealed against this decision.");
        }
    }
}
