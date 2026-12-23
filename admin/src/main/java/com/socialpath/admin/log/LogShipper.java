package com.socialpath.admin.log;

import com.mongodb.MongoException;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Carries the log from the outbox in MySQL to MongoDB. The rows are deleted
 * by their ids after MongoDB has confirmed exactly them; going by a date
 * would lose what was written earlier but committed later.
 */
@Component
public class LogShipper {

    private static final int PORTION = 500;
    private static final Logger LOG = LoggerFactory.getLogger(LogShipper.class);

    private final JdbcTemplate jdbc;
    private final LogStore store;
    private boolean away;

    public LogShipper(JdbcTemplate jdbc, LogStore store) {
        this.jdbc = jdbc;
        this.store = store;
    }

    private record Event(long id, Journal journal, Document document) {
    }

    /** Sends everything there is; when MongoDB is away, it waits for the next round. */
    @Scheduled(fixedDelayString = "${app.log.shipping-delay:5s}")
    public void ship() {
        try {
            int sent;
            do {
                sent = shipPortion();
            } while (sent == PORTION);
            away = false;
        } catch (MongoException e) {
            // Once per outage: a round comes every few seconds.
            if (!away) {
                LOG.warn("The log waits in MySQL, MongoDB does not take it: {}", e.getMessage());
            }
            away = true;
        }
    }

    private int shipPortion() {
        List<Event> events = jdbc.query("SELECT * FROM log_outbox ORDER BY id LIMIT " + PORTION, (row, number) -> {
            Document document = new Document("_id", row.getString("event_id"))
                    .append("at", Date.from(row.getObject("happened_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)))
                    .append("actor", row.getString("actor"))
                    .append("action", row.getString("action"));
            document.putAll(Document.parse(row.getString("details")));
            return new Event(row.getLong("id"), Journal.valueOf(row.getString("journal")), document);
        });
        Map<Journal, List<Event>> byJournal = events.stream().collect(Collectors.groupingBy(Event::journal));
        byJournal.forEach((journal, part) -> {
            store.add(journal, part.stream().map(Event::document).toList());
            jdbc.batchUpdate("DELETE FROM log_outbox WHERE id = ?",
                    part.stream().map(event -> new Object[] {event.id()}).toList());
        });
        return events.size();
    }
}
