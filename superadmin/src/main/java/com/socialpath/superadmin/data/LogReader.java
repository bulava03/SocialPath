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
import java.util.concurrent.TimeUnit;

/** Reads the superadmin's log in MongoDB; the program's account can do nothing else there. */
public class LogReader {

    private static final String DATABASE = "socialpath_log";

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
     * @param limit how many at most
     * @return the events, newest first
     */
    public List<LogEvent> latest(int limit) {
        try (MongoClient client = MongoClients.create(settings)) {
            return client.getDatabase(DATABASE).getCollection("superadmin_actions").find()
                    .sort(Sorts.descending("at")).limit(limit).map(LogReader::event).into(new ArrayList<>());
        } catch (MongoException e) {
            throw new StoreException("The log cannot be read now: MongoDB does not answer. Nothing is lost, "
                    + "and administrators can be changed as usual.", e);
        }
    }

    private static LogEvent event(Document stored) {
        return new LogEvent(LogEvent.Action.valueOf(stored.getString("action")),
                new Person(stored.getString("user"), stored.getString("name")), stored.getDate("at").toInstant());
    }
}
