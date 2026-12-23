package com.socialpath;

import com.mongodb.MongoException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.socialpath.log.Journal;
import com.socialpath.log.LogShipper;
import com.socialpath.log.LogStore;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.mongodb.MongoDBContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

/** The way of the log from MySQL to MongoDB, with both of them real. */
class LogShipperTest extends MySqlRepositoryTest {

    private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    static {
        // Removed by Testcontainers when the JVM exits.
        MONGO.start();
    }

    private MongoClient client;
    private LogStore store;
    private LogShipper shipper;

    @BeforeEach
    void setUp() {
        client = MongoClients.create(MONGO.getConnectionString());
        store = new LogStore(client, "log_" + UUID.randomUUID().toString().substring(0, 8));
        shipper = new LogShipper(jdbc, store);
    }

    @AfterEach
    void close() {
        client.close();
    }

    private void record(String action, Document details) {
        jdbc.update("""
                INSERT INTO log_outbox (event_id, journal, happened_at, actor, action, details)
                VALUES (?, 'SUPERADMIN_ACTIONS', UTC_TIMESTAMP(6), 'superadmin', ?, ?)
                """, UUID.randomUUID().toString(), action, details.toJson());
    }

    private List<Document> stored() {
        return store.latest(Journal.SUPERADMIN_ACTIONS, 2000);
    }

    private int waiting() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM log_outbox", Integer.class);
    }

    @Test
    void events_ReachMongo_AndLeaveTheOutbox() {
        record("APPOINT_ADMIN", new Document("user", "alex").append("name", "\"Quotes\", слова and 🙂\n{}"));

        shipper.ship();

        assertEquals(0, waiting());
        Document event = stored().getFirst();
        assertEquals("\"Quotes\", слова and 🙂\n{}", event.getString("name"));
        assertEquals("superadmin", event.getString("actor"));
        assertTrue(Duration.between(event.getDate("at").toInstant(), Instant.now()).abs().toMinutes() < 5,
                "the time is kept whatever the time zone");
    }

    @Test
    void manyEvents_AllArrive() {
        for (int i = 0; i < 1100; i++) {
            record("APPOINT_ADMIN", new Document("user", "u" + i));
        }
        shipper.ship();

        assertEquals(0, waiting());
        assertEquals(1100, stored().size());
    }

    @Test
    void anEventSentTwice_IsStoredOnce_AndDoesNotHoldUpNewOnes() {
        record("APPOINT_ADMIN", new Document("user", "alex"));
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM log_outbox");
        shipper.ship();

        // The site stopped after MongoDB had confirmed, but before the row was deleted.
        rows.forEach(row -> jdbc.update("""
                INSERT INTO log_outbox (event_id, journal, happened_at, actor, action, details) VALUES (?, ?, ?, ?, ?, ?)
                """, row.get("event_id"), row.get("journal"), row.get("happened_at"), row.get("actor"),
                row.get("action"), row.get("details")));
        record("REMOVE_ADMIN", new Document("user", "alex"));
        shipper.ship();

        assertEquals(0, waiting());
        assertEquals(List.of("APPOINT_ADMIN", "REMOVE_ADMIN"), stored().stream()
                .map(event -> event.getString("action")).sorted().toList());
    }

    @Test
    void withoutMongo_TheLogWaits() {
        record("APPOINT_ADMIN", new Document("user", "alex"));
        LogStore away = mock(LogStore.class);
        MongoException timeout = new MongoTimeoutException("away");
        doThrow(timeout).when(away).add(any(), any());

        new LogShipper(jdbc, away).ship();
        assertEquals(1, waiting());

        shipper.ship();
        assertEquals(0, waiting());
        assertEquals(1, stored().size());
    }
}
