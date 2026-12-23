package com.socialpath;

import com.socialpath.dto.response.DecisionView;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.service.DecisionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a user learns about the decisions, and appeals against them. */
@Import(DecisionService.class)
class DecisionServiceTest extends MySqlRepositoryTest {

    @Autowired
    private DecisionService decisions;

    @BeforeEach
    void people() {
        user("alex");
        user("bob");
    }

    private long block(String until, String lifted) {
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, made_at, blocked_until, lifted_at) "
                + "VALUES ('BLOCK', 'alex', 'ABUSE', '2026-01-01', " + until + ", " + lifted + ")");
        return jdbc.queryForObject("SELECT MAX(id) FROM decisions", Long.class);
    }

    private DecisionView only() {
        return decisions.about("alex").getFirst();
    }

    @Test
    void aBlock_IsToldAsItStandsNow() {
        block("NULL", "NULL");
        assertEquals("Your account is blocked", only().title());
        block("'2999-01-05 10:30'", "NULL");
        assertEquals("Your account is blocked until 5 January 2999, 10:30 (UTC)", only().title());
        block("'2026-01-02'", "NULL");
        assertEquals("Your account was blocked until 2 January 2026, 00:00 (UTC)", only().title());
        block("NULL", "'2026-01-02'");
        assertEquals("Your account was blocked, the block was lifted on 2 January 2026, 00:00 (UTC)", only().title());
        assertEquals("Insults or threats", only().reason());
        assertTrue(decisions.anyAbout("alex"));
        assertFalse(decisions.anyAbout("bob"));
    }

    @Test
    void aDeletedPost_TellsUntilWhenItCanBeRestored() {
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, post_text, made_at, restorable_until) "
                + "VALUES ('DELETE_POST', 'alex', 'SPAM', 'A joke', '2026-01-01', '2999-01-01')");
        assertEquals("Your post was deleted", only().title());
        assertEquals(2999, only().restorableUntil().getYear());

        jdbc.update("UPDATE decisions SET lifted_at = '2026-01-02'");
        assertEquals("Your post was deleted, and restored on 2 January 2026, 00:00 (UTC)", only().title());
        assertNull(only().restorableUntil());

        jdbc.update("UPDATE decisions SET lifted_at = NULL, restorable_until = '2026-01-02'");
        assertNull(only().restorableUntil());
    }

    @Test
    void aDecision_IsAppealedAgainstOnce_EvenWhenTheBlockIsOver() {
        long over = block("'2026-01-02'", "NULL");
        decisions.appeal("alex", over, "  I was not rude ");
        assertEquals("I was not rude", only().appeal());
        assertNull(only().conclusion());
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal("alex", over, "Once more"));

        long another = block("NULL", "NULL");
        decisions.appeal("alex", another, "Another matter");
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM appeals", Integer.class));
    }

    @Test
    void aDecisionWithoutASubject_CannotBeAppealedAgainst() {
        long decision = block("NULL", "NULL");
        jdbc.update("UPDATE decisions SET moot_at = NOW(6)");
        assertTrue(only().moot());
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal("alex", decision, "Still"));
    }

    @Test
    void appeals_ThatMakeNoSense_AreRefused() {
        long decision = block("NULL", "NULL");
        assertThrows(ResourceNotFoundException.class, () -> decisions.appeal("bob", decision, "Not mine"));
        assertThrows(ResourceNotFoundException.class, () -> decisions.appeal("alex", 404, "No such"));
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal("alex", decision, " "));
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal("alex", decision, "x".repeat(1001)));
    }

    @Test
    void aDecisionOverturnedAlongWithAnother_ShowsTheSameAnswer() {
        long first = block("NULL", "NULL");
        long second = block("NULL", "NULL");
        decisions.appeal("alex", second, "Wrong");
        jdbc.update("UPDATE appeals SET status = 'OVERTURNED', conclusion = 'A misunderstanding'");
        jdbc.update("UPDATE decisions SET overturned_by = (SELECT id FROM appeals) WHERE id IN (?, ?)", first, second);

        List<DecisionView> both = decisions.about("alex");
        assertTrue(both.stream().allMatch(DecisionView::mistaken));
        assertTrue(both.stream().allMatch(decision -> "A misunderstanding".equals(decision.conclusion())));
        assertNull(both.get(1).appeal());
    }
}
