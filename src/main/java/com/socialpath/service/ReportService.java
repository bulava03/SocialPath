package com.socialpath.service;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.dto.response.ReportView;
import com.socialpath.entity.Publication;
import com.socialpath.entity.ReportReason;
import com.socialpath.entity.User;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.repository.CommentsRepository;
import com.socialpath.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Takes users' reports about posts and other users, and tells what became of
 * them. The site only writes them down; who looks at them it does not know.
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private static final int COMMENT_LENGTH = 500;
    /** A user may do something new, so they can be reported again, but not every minute. */
    private static final int DAYS_BETWEEN = 7;
    private static final String REPEATED = "You have already reported this.";

    private final CommentsRepository commentsRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbc;

    /**
     * Reports a post or comment. Nobody can report the same one twice.
     * @param reporter the signed-in user
     * @param publicationId the post or comment
     * @param form why
     */
    @Transactional
    public void reportPublication(String reporter, Long publicationId, ReportForm form) {
        Publication publication = commentsRepository.findById(publicationId)
                .orElseThrow(() -> new ResourceNotFoundException("This post has been deleted."));
        requireOther(reporter, publication.getAuthorId());
        String comment = commentOf(form);
        // The unique key also stops a second click made at the same moment.
        int added = jdbc.update("""
                INSERT IGNORE INTO reports (kind, publication_id, post_ref, parent_ref, user_login, reporter_login, reason,
                    comment, created_at)
                VALUES ('PUBLICATION', ?, ?, ?, ?, ?, ?, ?, ?)
                """, publicationId, publicationId, publication.getParentId(), publication.getAuthorId(), reporter, form.reason().name(), comment, now());
        if (added == 0) {
            throw new IllegalArgumentException(REPEATED);
        }
    }

    /**
     * Reports a user; once a week at most.
     * @param reporter the signed-in user
     * @param login the reported user
     * @param form why
     */
    @Transactional
    public void reportUser(String reporter, String login, ReportForm form) {
        User user = userRepository.findByLogin(login);
        // A registration still waiting for its phone code is not an account yet.
        if (user == null || user.getPendingSince() != null) {
            throw new ResourceNotFoundException("User not found");
        }
        requireOther(reporter, user.getLogin());
        String comment = commentOf(form);
        int added = jdbc.update("""
                INSERT INTO reports (kind, user_login, reporter_login, reason, comment, created_at)
                SELECT 'USER', ?, ?, ?, ?, ? FROM DUAL WHERE NOT EXISTS (
                    SELECT 1 FROM reports
                    WHERE kind = 'USER' AND user_login = ? AND reporter_login = ? AND created_at > ?)
                """, user.getLogin(), reporter, form.reason().name(), comment, now(),
                user.getLogin(), reporter, now().minusDays(DAYS_BETWEEN));
        if (added == 0) {
            throw new IllegalArgumentException(REPEATED);
        }
    }

    /**
     * The reports of a user.
     * @param reporter the user
     * @return the reports, newest first
     */
    public List<ReportView> of(String reporter) {
        return jdbc.query("""
                SELECT r.id, r.kind, r.reason, r.comment, r.created_at, r.outcome, r.closed_at, r.user_login,
                    u.first_name, u.last_name, p.text
                FROM reports r JOIN users u ON u.login = r.user_login LEFT JOIN publications p ON p.id = r.publication_id
                WHERE r.reporter_login = ? ORDER BY r.id DESC
                """, (row, number) -> new ReportView(row.getLong("id"), row.getString("kind").equals("PUBLICATION"),
                row.getString("user_login"),
                row.getString("first_name") + (row.getString("last_name") == null ? "" : " " + row.getString("last_name")),
                row.getString("text"), ReportReason.valueOf(row.getString("reason")).getLabel(), row.getString("comment"),
                row.getObject("created_at", LocalDateTime.class), stateOf(row.getString("outcome")),
                row.getObject("closed_at", LocalDateTime.class)), reporter);
    }

    static String stateOf(String outcome) {
        if (outcome == null) {
            return "Being considered";
        }
        return switch (outcome) {
            case "ACTION_TAKEN" -> "Measures have been taken";
            case "DISMISSED" -> "No violation was found";
            case "PARENT_GONE" -> "Closed: the post or comment it was under has been deleted";
            default -> "Closed: it has already been deleted";
        };
    }

    public boolean anyOf(String reporter) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM reports WHERE reporter_login = ?)",
                Boolean.class, reporter));
    }

    private static void requireOther(String reporter, String reported) {
        if (reporter.equals(reported)) {
            throw new IllegalArgumentException("You cannot report yourself.");
        }
    }

    /**
     * Checks the form.
     * @param form the form
     * @return the comment, null when there is none
     */
    private static String commentOf(ReportForm form) {
        if (form.reason() == null) {
            throw new IllegalArgumentException("Choose a reason.");
        }
        String comment = form.comment() == null || form.comment().isBlank() ? null : form.comment().strip();
        if (comment == null && form.reason() == ReportReason.OTHER) {
            throw new IllegalArgumentException("Describe what is wrong.");
        }
        if (comment != null && comment.length() > COMMENT_LENGTH) {
            throw new IllegalArgumentException("The comment is too long: up to 500 characters.");
        }
        return comment;
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
