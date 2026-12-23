package com.socialpath.admin.log;

import org.bson.Document;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Where actions are written down. They go to a table of MySQL first, within
 * the transaction of the action itself, and {@link LogShipper} carries them
 * to MongoDB: an action is never logged without having happened, nor lost
 * while MongoDB is away.
 */
@Component
public class ActionLog {

    private final JdbcClient jdbc;
    private final Clock clock;

    public ActionLog(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Writes down what an administrator did; to be called in the transaction of the action.
     * @param admin their login
     * @param action what was done
     * @param details more about it
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void action(String admin, String action, Document details) {
        write(Journal.ADMIN_ACTIONS, admin, action, details);
    }

    /**
     * Writes down whom a task or an appeal went to; in the transaction as well.
     * @param what "task" or "appeal"
     * @param id its id
     * @param user who it is about
     * @param from whose it was, or null
     * @param to whose it is now, or null when there is nobody to give it to
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void assignment(String what, long id, String user, String from, String to) {
        String action = to == null ? "RETURN" : from == null ? "ASSIGN" : "REASSIGN";
        write(Journal.TASK_ASSIGNMENTS, null, action,
                new Document(what, id).append("user", user).append("from", from).append("to", to));
    }

    /**
     * Writes down that something was closed without a decision; in the transaction as well.
     * @param what "task", "appeal" or "decision"
     * @param id its id
     * @param user who it is about
     * @param reason why
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closed(String what, long id, String user, String reason) {
        write(Journal.TASK_ASSIGNMENTS, null, "CLOSE",
                new Document(what, id).append("user", user).append("reason", reason));
    }

    private void write(Journal journal, String actor, String action, Document details) {
        jdbc.sql("""
                INSERT INTO log_outbox (event_id, journal, happened_at, actor, action, details)
                VALUES (?, ?, ?, ?, ?, ?)
                """).params(UUID.randomUUID().toString(), journal.name(), LocalDateTime.now(clock), actor, action,
                        details.toJson()).update();
    }
}
