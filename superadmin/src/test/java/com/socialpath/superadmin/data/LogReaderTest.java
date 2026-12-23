package com.socialpath.superadmin.data;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LogReaderTest {

    private static String line(Document event) {
        LogEvent shown = LogReader.event(event.append("at", new Date()));
        return shown.title() + ": " + shown.text();
    }

    @Test
    void events_AreToldInWords_WithWhatTheyHave() {
        assertEquals("Appointed: Anna Smith (anna)", line(new Document("action", "APPOINT_ADMIN")
                .append("actor", "superadmin").append("user", "anna").append("name", "Anna Smith")));
        assertEquals("Blocked: by anna, about bob, task 5, for DAY, reason SPAM", line(new Document("action", "BLOCK")
                .append("actor", "anna").append("user", "bob").append("task", 5L).append("period", "DAY")
                .append("reason", "SPAM")));
        assertEquals("Taken back: about bob, appeal 7, from anna", line(new Document("action", "RETURN")
                .append("appeal", 7L).append("user", "bob").append("from", "anna").append("to", null)));
        assertEquals("SOMETHING_NEW: by anna", line(new Document("action", "SOMETHING_NEW").append("actor", "anna")));
    }
}
