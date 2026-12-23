package com.socialpath.service;

import com.socialpath.dto.response.BlockView;
import com.socialpath.dto.response.DecisionView;
import com.socialpath.dto.response.DecisionView.Appeal;
import com.socialpath.dto.response.DecisionView.State;
import com.socialpath.entity.BlockReason;
import com.socialpath.entity.ReportReason;
import com.socialpath.entity.User;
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
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What administrators have decided about a user, and the user's appeals.
 * Decisions are made on the admin server; the site shows them and takes
 * appeals, also against blocks that are over. A decision can be appealed
 * against until three different administrators have found it right.
 */
@Service
@RequiredArgsConstructor
public class DecisionService {

    private static final int APPEAL_LENGTH = 1000;
    /** Blocks without an end are stored with this year. */
    private static final int FOREVER = 9999;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);

    /** Why there is nothing to appeal for. */
    private static final Map<String, String> MOOT = Map.of(
            "PARENT_GONE", "The post or comment yours was under has been deleted, so there is nowhere to restore it to.",
            "PARENT_EXPIRED", "The post or comment yours was under had been deleted by an administrator and was not restored "
                    + "in time, so there is nowhere to restore yours to.",
            "PARENT_FINAL", "Three administrators have agreed that the post or comment yours was under stays deleted, so "
                    + "there is nowhere to restore yours to.");

    private final JdbcTemplate jdbc;

    /**
     * An appeal as it is stored.
     * @param decision the decision
     * @param status OPEN, UPHELD, OVERTURNED or CLOSED
     * @param text the user's words
     * @param conclusion the answer, or null
     */
    private record Stored(long decision, String status, String text, String conclusion) {
    }

    /**
     * All decisions about a user.
     * @param login the user
     * @return the decisions, newest first
     */
    public List<DecisionView> about(String login) {
        Map<Long, List<Stored>> appeals = jdbc.query("""
                SELECT a.decision_id, a.status, a.text, a.conclusion FROM appeals a JOIN decisions d ON d.id = a.decision_id
                WHERE d.user_login = ? ORDER BY a.decision_id, a.instance
                """, (row, number) -> new Stored(row.getLong("decision_id"), row.getString("status"),
                row.getString("text"), row.getString("conclusion")), login).stream()
                .collect(Collectors.groupingBy(Stored::decision));
        return jdbc.query("""
                SELECT d.id, d.kind, d.reason, d.note AS explanation, d.closed_with, d.post_text, d.made_at,
                    d.blocked_until, d.lifted_at, d.restorable_until, d.moot_at, d.moot_reason, d.overturned_by, IF(o.decision_id = d.id, NULL, o.conclusion) AS note
                FROM decisions d LEFT JOIN appeals o ON o.id = d.overturned_by
                WHERE d.user_login = ? ORDER BY d.id DESC
                """, (row, number) -> view(row, appeals.getOrDefault(row.getLong("id"), List.of())), login);
    }

    private static DecisionView view(ResultSet row, List<Stored> appeals) throws SQLException {
        boolean closed = row.getObject("closed_with") != null;
        int confirmed = closed ? DecisionView.INSTANCES
                : 1 + (int) appeals.stream().filter(each -> each.status().equals("UPHELD")).count();
        State state = stateOf(row, appeals, confirmed);
        String note = switch (state) {
            case MOOT -> MOOT.get(row.getString("moot_reason"));
            case FINAL -> closed ? "Closed with the permanent block of the account: the decision is final."
                    : "Found right by 3 of 3 administrators: the decision is final.";
            default -> row.getString("note");
        };
        return new DecisionView(row.getLong("id"), title(row), reasonOf(row, row.getString("kind").equals("BLOCK")),
                row.getString("post_text"), time(row, "made_at"), restorableUntil(row, state), state, confirmed,
                appeals.stream().map(each -> new Appeal(each.text(), each.conclusion())).toList(), note);
    }

    // What a permanent block has taken returns with the block, not by an appeal of its own.
    private static LocalDateTime restorableUntil(ResultSet row, State state) throws SQLException {
        LocalDateTime until = time(row, "restorable_until");
        boolean kept = until != null && until.isAfter(now()) && time(row, "lifted_at") == null
                && row.getObject("closed_with") == null && row.getString("kind").equals("DELETE_POST");
        return kept && state != State.MOOT && state != State.MISTAKEN ? until : null;
    }

    /**
     * Puts the grounds of a decision into words.
     * @param row a row with the reason and the explanation
     * @param block whether it is a block, which has reasons of its own
     * @return the usual reason with what the administrator has added, or only that when no usual one fitted
     */
    private static String reasonOf(ResultSet row, boolean block) throws SQLException {
        String reason = row.getString("reason");
        String explanation = row.getString("explanation");
        if (explanation == null) {
            return labelOf(reason, block);
        }
        return reason.equals("OTHER") ? explanation : labelOf(reason, block) + ": " + explanation;
    }

    private static String labelOf(String reason, boolean block) {
        return block ? BlockReason.valueOf(reason).getLabel() : ReportReason.valueOf(reason).getLabel();
    }

    private static State stateOf(ResultSet row, List<Stored> appeals, int confirmed) throws SQLException {
        if (row.getObject("overturned_by") != null) {
            return State.MISTAKEN;
        }
        if (row.getObject("moot_at") != null) {
            return State.MOOT;
        }
        if (appeals.stream().anyMatch(each -> each.status().equals("OPEN"))) {
            return State.CONSIDERED;
        }
        return confirmed >= DecisionView.INSTANCES ? State.FINAL : State.APPEALABLE;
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
        return "Your account " + (until.isAfter(now()) ? "is" : "was") + " blocked until " + TIME.format(until) + " (UTC)";
    }

    private static LocalDateTime time(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class);
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    public boolean anyAbout(String login) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM decisions WHERE user_login = ?)",
                Boolean.class, login));
    }

    /**
     * The block a user is under. Of several the one that ends last counts,
     * and it is final when nothing that long can be appealed against.
     * @param user the user
     * @return the block, or null when the account is not blocked
     */
    public BlockView blockOf(User user) {
        if (!user.isBlocked()) {
            return null;
        }
        boolean permanent = user.getBan().getYear() == FOREVER;
        List<Block> longest = jdbc.query("""
                SELECT d.reason, d.note AS explanation, IF(d.closed_with IS NULL, 1 + (
                        SELECT COUNT(*) FROM appeals a WHERE a.decision_id = d.id AND a.status = 'UPHELD'), 3) AS confirmed,
                    (SELECT a.conclusion FROM appeals a WHERE a.decision_id = d.id AND a.status = 'UPHELD'
                        ORDER BY a.instance DESC LIMIT 1) AS conclusion
                FROM decisions d WHERE d.user_login = ? AND d.kind = 'BLOCK' AND d.lifted_at IS NULL
                    AND (d.blocked_until IS NULL OR d.blocked_until = ?) ORDER BY confirmed, d.id DESC
                """, (row, number) -> new Block(reasonOf(row, true),
                row.getInt("confirmed"), row.getString("conclusion")), user.getLogin(), user.getBan());
        Block block = longest.isEmpty() ? new Block(null, DecisionView.INSTANCES, null) : longest.getFirst();
        boolean isFinal = block.confirmed() >= DecisionView.INSTANCES;
        return new BlockView(permanent ? "Your account is blocked permanently"
                : "Your account is blocked until " + TIME.format(user.getBan()) + " (UTC)",
                noteOf(permanent, isFinal), permanent, isFinal, block.reason(), block.conclusion());
    }

    private static String noteOf(boolean permanent, boolean isFinal) {
        if (permanent) {
            return isFinal ? "Three administrators have considered this decision and found it right. It is final."
                    : "The block has no end, and everything you have written is deleted. Only an appeal against the block "
                    + "can bring it all back, if the decision turns out to be mistaken.";
        }
        return isFinal ? "Three administrators have found this decision right, so the block stays until then. After that "
                + "the account opens by itself. You can still appeal against deleted posts."
                : "After that the account opens by itself. If you think the decision is mistaken, you can appeal and need "
                + "not wait.";
    }

    /**
     * A block in force.
     * @param reason why
     * @param confirmed how many administrators have found it right
     * @param conclusion the last answer to an appeal, or null
     */
    private record Block(String reason, int confirmed, String conclusion) {
    }

    /**
     * Takes an appeal against one decision.
     * @param user the user the decision is about
     * @param decision the decision
     * @param text why it is wrong
     */
    @Transactional
    public void appeal(User user, long decision, String text) {
        String words = text == null ? "" : text.strip();
        if (words.isEmpty()) {
            throw new IllegalArgumentException("Explain why the decision is wrong.");
        }
        if (words.length() > APPEAL_LENGTH) {
            throw new IllegalArgumentException("The appeal is too long: up to 1000 characters.");
        }
        DecisionView subject = about(user.getLogin()).stream().filter(each -> each.id() == decision).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Decision not found: " + decision));
        BlockView block = blockOf(user);
        String refusal = block != null && block.isLastWord() ? "The block is final." : switch (subject.state()) {
            case APPEALABLE -> null;
            case CONSIDERED -> "Your appeal against this decision is being considered.";
            case FINAL -> "Three administrators have agreed on this decision: it is final.";
            case MISTAKEN -> "The decision has already been found mistaken.";
            case MOOT -> "What your comment was under has been deleted: there is nothing to appeal for.";
        };
        // The unique key stops a second click made at the same moment.
        if (refusal != null || jdbc.update("""
                INSERT IGNORE INTO appeals (decision_id, instance, text, created_at) VALUES (?, ?, ?, ?)
                """, decision, subject.confirmed() + 1, words, now()) == 0) {
            throw new IllegalArgumentException(refusal != null ? refusal : "Your appeal is being considered.");
        }
    }
}
