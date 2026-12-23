package com.socialpath.admin.review;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;

/** Tells users what has happened to their posts, appeals and reports; the site shows it under the bell. */
@Repository
class NotificationStore {

    /** What a user can be told; stored by name. */
    enum Kind {
        /** Their post or comment was deleted. */
        POST_DELETED,
        /** It was put back. */
        POST_RESTORED,
        /** Their account was blocked. */
        BLOCKED,
        /** The block was lifted. */
        UNBLOCKED,
        /** The decision was found right. */
        APPEAL_REJECTED,
        /** The decision was found mistaken. */
        APPEAL_ACCEPTED,
        /** There was nothing left to appeal for. */
        APPEAL_CLOSED,
        /** The decision was found mistaken while another was appealed against. */
        FOUND_MISTAKEN,
        /** Their report was closed. */
        REPORT_CLOSED
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    NotificationStore(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Tells a user about a decision.
     * @param user the user the decision is about
     * @param kind what has happened
     * @param decision the decision, or null when there is no single one
     */
    void aboutDecision(String user, Kind kind, Long decision) {
        jdbc.sql("INSERT INTO notifications (user_login, kind, decision_id, created_at) VALUES (?, ?, ?, ?)")
                .params(user, kind.name(), decision, now()).update();
    }

    /**
     * Tells whoever sent a report that it is closed.
     * @param report the report
     */
    void reportClosed(long report) {
        jdbc.sql("""
                INSERT INTO notifications (user_login, kind, report_id, created_at)
                SELECT reporter_login, 'REPORT_CLOSED', id, ? FROM reports WHERE id = ?
                """).params(now(), report).update();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
