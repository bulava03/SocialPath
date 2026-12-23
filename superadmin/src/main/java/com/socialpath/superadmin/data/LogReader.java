package com.socialpath.superadmin.data;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.MongoException;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.model.Sorts;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Reads the log in MongoDB; the program's account can do nothing else there. */
public class LogReader {

    private static final String DATABASE = "socialpath_log";
    private static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("APPOINT_ADMIN", "Appointed"), Map.entry("REMOVE_ADMIN", "Removed"),
            Map.entry("NEW_CODE", "New code"), Map.entry("SIGN_IN", "Signed in"),
            Map.entry("CHOOSE_PASSWORD", "Chose a password"), Map.entry("DISMISS", "Dismissed reports"),
            Map.entry("DELETE_POST", "Deleted a post"), Map.entry("BLOCK", "Blocked"),
            Map.entry("UNBLOCK", "Unblocked"), Map.entry("RESTORE_POST", "Restored a post"), Map.entry("UPHOLD", "Rejected an appeal"),
            Map.entry("OVERTURN", "Accepted an appeal"), Map.entry("ASSIGN", "Given"),
            Map.entry("REASSIGN", "Passed on"), Map.entry("RETURN", "Taken back"), Map.entry("CLOSE", "Closed"));

    private final MongoClientSettings settings;

    /**
     * Creates the reader.
     * @param address where MongoDB is
     * @param password the superadmin's password, the same as in MySQL
     */
    public LogReader(LocalAddress address, String password) {
        settings = MongoClientSettings.builder()
                .applyToClusterSettings(cluster -> cluster
                        .hosts(List.of(new ServerAddress(address.host(), address.port())))
                        .serverSelectionTimeout(5, TimeUnit.SECONDS))
                .credential(MongoCredential.createCredential(AdminStore.ACCOUNT, DATABASE, password.toCharArray()))
                .build();
    }

    /**
     * The latest events.
     * @param journal the part of the log
     * @param limit how many at most
     * @return the events, newest first
     */
    public List<LogEvent> latest(LogEvent.Journal journal, int limit) {
        try (MongoClient client = MongoClients.create(settings)) {
            return client.getDatabase(DATABASE).getCollection(journal.name().toLowerCase(Locale.ROOT)).find()
                    .sort(Sorts.descending("at")).limit(limit).map(LogReader::event).into(new ArrayList<>());
        } catch (MongoException e) {
            throw new StoreException("The log cannot be read now: MongoDB does not answer. Nothing is lost, "
                    + "and administrators can be changed as usual.", e);
        }
    }

    /**
     * Puts a stored event into words.
     * @param stored the event
     * @return the line to show
     */
    static LogEvent event(Document stored) {
        String action = stored.getString("action");
        return new LogEvent(TITLES.getOrDefault(action, action), textOf(stored), stored.getDate("at").toInstant());
    }

    private static String textOf(Document stored) {
        String user = stored.getString("user");
        String name = stored.getString("name");
        if (name != null) {
            return name + " (" + user + ")";
        }
        // Only what the event has: each kind has details of its own.
        return Stream.of(part("by ", stored.get("actor")), part("about ", user), part("task ", stored.get("task")),
                part("appeal ", stored.get("appeal")), part("decision ", stored.get("decision")), part("decided by ", stored.get("decidedBy")),
                part("from ", stored.get("from")), part("to ", stored.get("to")), part("for ", stored.get("period")),
                part("reason ", stored.get("reason")), part("", quoted(stored.getString("text"))),
                part("", quoted(stored.getString("conclusion"))))
                .filter(Objects::nonNull).collect(Collectors.joining(", "));
    }

    private static String part(String label, Object value) {
        return value == null ? null : label + value;
    }

    private static String quoted(String text) {
        return text == null || text.isBlank() ? null : "\"" + text.strip() + "\"";
    }
}
