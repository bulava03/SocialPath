package com.socialpath;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.dto.response.ReportView;
import com.socialpath.entity.ReportReason;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.repository.UserRepository;
import com.socialpath.service.ReportService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reports with the real SQL, whose keys keep them from being repeated. */
@Import(ReportService.class)
class ReportServiceTest extends MySqlRepositoryTest {

    private static final ReportForm SPAM = new ReportForm(ReportReason.SPAM, null);

    @Autowired
    private ReportService reports;
    @Autowired
    private UserRepository users;
    @Autowired
    private EntityManager entities;

    @BeforeEach
    void setUp() {
        user("alex");
        user("bob");
        user("carol");
    }

    private long post(String author) {
        jdbc.update("INSERT INTO publications (author_login, text, created_at) VALUES (?, 'Text', NOW(6))", author);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private int stored() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM reports", Integer.class);
    }

    @Test
    void aPost_IsReportedByEachPersonOnce() {
        long post = post("alex");
        reports.reportPublication("bob", post, new ReportForm(ReportReason.OTHER, "  Look at this  "));
        assertThrows(IllegalArgumentException.class, () -> reports.reportPublication("bob", post, SPAM));

        Map<String, Object> report = jdbc.queryForMap("SELECT * FROM reports");
        assertEquals("alex", report.get("user_login"));
        assertEquals("Look at this", report.get("comment"));
        reports.reportPublication("carol", post, SPAM);
        assertEquals(2, stored());
    }

    @Test
    void theReporter_SeesWhatBecameOfTheReport() {
        long post = post("alex");
        reports.reportPublication("bob", post, SPAM);
        reports.reportUser("bob", "carol", new ReportForm(ReportReason.ABUSE, "Rude"));
        assertTrue(reports.anyOf("bob"));
        assertFalse(reports.anyOf("alex"));

        List<ReportView> sent = reports.of("bob");
        assertEquals("Being considered", sent.get(1).state());
        assertEquals("Text", sent.get(1).text());
        assertEquals("Rude", sent.get(0).comment());
        for (var state : Map.of("ACTION_TAKEN", "Measures have been taken", "DISMISSED", "No violation was found",
                "POST_GONE", "Closed: it has already been deleted",
                "PARENT_GONE", "Closed: the post or comment it was under has been deleted").entrySet()) {
            jdbc.update("UPDATE reports SET outcome = ?", state.getKey());
            assertEquals(state.getValue(), reports.of("bob").getFirst().state());
        }
    }

    @Test
    void aReport_OutlivesItsPost() {
        long post = post("alex");
        reports.reportPublication("bob", post, SPAM);
        jdbc.update("DELETE FROM publications WHERE id = ?", post);
        assertNull(jdbc.queryForMap("SELECT * FROM reports").get("publication_id"));
    }

    @Test
    void aUser_IsReportedAgain_AfterAWeek() {
        reports.reportUser("bob", "alex", SPAM);
        assertThrows(IllegalArgumentException.class, () -> reports.reportUser("bob", "alex", SPAM));
        reports.reportUser("carol", "alex", SPAM);
        // A report about a post is another matter.
        reports.reportPublication("bob", post("alex"), SPAM);

        jdbc.update("UPDATE reports SET created_at = created_at - INTERVAL 8 DAY");
        reports.reportUser("bob", "alex", SPAM);
        assertEquals(4, stored());
    }

    @Test
    void reports_ThatMakeNoSense_AreRefused() {
        long post = post("alex");
        assertThrows(IllegalArgumentException.class, () -> reports.reportPublication("alex", post, SPAM));
        assertThrows(IllegalArgumentException.class, () -> reports.reportUser("alex", "alex", SPAM));
        assertThrows(IllegalArgumentException.class,
                () -> reports.reportUser("bob", "alex", new ReportForm(null, "Why not")));
        assertThrows(IllegalArgumentException.class,
                () -> reports.reportUser("bob", "alex", new ReportForm(ReportReason.OTHER, " ")));
        assertThrows(IllegalArgumentException.class,
                () -> reports.reportUser("bob", "alex", new ReportForm(ReportReason.SPAM, "x".repeat(501))));
        assertThrows(ResourceNotFoundException.class, () -> reports.reportUser("bob", "nobody", SPAM));
        assertThrows(ResourceNotFoundException.class, () -> reports.reportPublication("bob", 404L, SPAM));
        assertEquals(0, stored());
    }

    @Test
    void savingAProfile_ReadBeforeABlock_DoesNotLiftIt() {
        var stale = users.findByLogin("alex");
        entities.detach(stale);
        jdbc.update("UPDATE users SET ban = '9999-12-31' WHERE login = 'alex'");
        stale.setCity("Springfield");
        users.saveAndFlush(stale);
        entities.clear();

        assertEquals("Springfield", users.findByLogin("alex").getCity());
        assertTrue(users.findByLogin("alex").isBlocked());
    }
}
