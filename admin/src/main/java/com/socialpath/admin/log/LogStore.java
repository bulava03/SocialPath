package com.socialpath.admin.log;

import com.mongodb.MongoBulkWriteException;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.InsertManyOptions;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** The log in MongoDB. It is only added to and read, never changed. */
@Component
public class LogStore {

    private static final int DUPLICATE = 11000;

    private final MongoDatabase database;

    /**
     * Creates the store; it connects when it is first used.
     * @param client the connection to MongoDB
     * @param name the database with the log
     */
    public LogStore(MongoClient client, @Value("${app.log.database}") String name) {
        // Majority: an answer means the events are on disk.
        this.database = client.getDatabase(name).withWriteConcern(WriteConcern.MAJORITY);
    }

    /**
     * Adds events, leaving out those that are already there.
     * @param journal the part of the log
     * @param events the events, each with its _id
     * @throws com.mongodb.MongoException when any of them may not have been stored
     */
    public void add(Journal journal, List<Document> events) {
        MongoCollection<Document> collection = database.getCollection(journal.collection());
        collection.createIndex(Indexes.descending("at"));
        try {
            collection.insertMany(events, new InsertManyOptions().ordered(false));
        } catch (MongoBulkWriteException e) {
            // Sent before, but the site stopped before it could delete them from the outbox.
            boolean onlyRepeated = e.getWriteConcernError() == null
                    && e.getWriteErrors().stream().allMatch(error -> error.getCode() == DUPLICATE);
            if (!onlyRepeated) {
                throw e;
            }
        }
    }

    /**
     * The latest events.
     * @param journal the part of the log
     * @param limit how many at most
     * @return the events, newest first
     */
    public List<Document> latest(Journal journal, int limit) {
        return database.getCollection(journal.collection()).find().sort(Sorts.descending("at"))
                .limit(limit).into(new ArrayList<>());
    }
}
