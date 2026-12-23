package com.socialpath;

import com.socialpath.dto.response.BlockView;
import com.socialpath.dto.response.DecisionView;
import com.socialpath.dto.response.DecisionView.State;
import com.socialpath.entity.User;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.repository.UserRepository;
import com.socialpath.service.DecisionService;
import jakarta.persistence.EntityManager;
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
    @Autowired
    private UserRepository users;
    @Autowired
    private EntityManager entities;

    @BeforeEach
    void people() {
        user("alex");
        user("bob");
    }

    private long block(String until, String lifted) {
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, made_at, blocked_until, lifted_at) "
                + "VALUES ('BLOCK', 'alex', 'REPEATED', '2026-01-01', " + until + ", " + lifted + ")");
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
        assertEquals("Too many violations", only().reason());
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

    private void answer(String verdict, String conclusion) {
        jdbc.update("UPDATE appeals SET status = ?, conclusion = ? WHERE status = 'OPEN'", verdict, conclusion);
    }

    private User alex() {
        entities.clear();
        return users.findByLogin("alex");
    }

    @Test
    void aDecision_IsAppealedAgainst_UntilThreeHaveFoundItRight() {
        long over = block("'2026-01-02'", "NULL");
        decisions.appeal(alex(), over, "  I was not rude ");
        assertEquals("I was not rude", only().appeals().getFirst().text());
        assertEquals(State.CONSIDERED, only().state());
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal(alex(), over, "Once more"));

        answer("UPHELD", "You were");
        assertEquals(State.APPEALABLE, only().state());
        assertEquals(2, only().confirmed());
        decisions.appeal(alex(), over, "Really not");
        answer("UPHELD", "Really were");
        assertEquals(State.FINAL, only().state());
        assertEquals(List.of("You were", "Really were"),
                only().appeals().stream().map(DecisionView.Appeal::conclusion).toList());
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal(alex(), over, "And again"));
    }

    private void confirmTwice(long decision) {
        for (int i = 0; i < 2; i++) {
            decisions.appeal(alex(), decision, "Wrong");
            answer("UPHELD", "Right " + i);
        }
    }

    @Test
    void aFinalBlockWithoutAnEnd_IsTheLastWord() {
        assertNull(decisions.blockOf(alex()));
        long first = block("NULL", "NULL");
        long post = decision("DELETE_POST");
        jdbc.update("UPDATE users SET ban = '9999-12-31' WHERE login = 'alex'");
        BlockView block = decisions.blockOf(alex());
        assertEquals("Your account is blocked permanently", block.title());
        assertTrue(block.permanent());
        assertFalse(block.finalDecision() || block.isLastWord());

        confirmTwice(first);
        assertTrue(decisions.blockOf(alex()).isLastWord());
        assertEquals("Right 1", decisions.blockOf(alex()).conclusion());
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal(alex(), post, "Give it back"));

        // A second one, which has not been considered yet, opens the way again.
        block("NULL", "NULL");
        assertFalse(decisions.blockOf(alex()).isLastWord());
    }

    @Test
    void aFinalBlockWithAnEnd_LeavesAppealsForDeletedPosts() {
        long week = block("'2999-01-05 10:30'", "NULL");
        block("'2998-01-01'", "NULL");
        long post = decision("DELETE_POST");
        jdbc.update("UPDATE users SET ban = '2999-01-05 10:30' WHERE login = 'alex'");
        assertEquals("Your account is blocked until 5 January 2999, 10:30 (UTC)", decisions.blockOf(alex()).title());
        confirmTwice(week);
        assertTrue(decisions.blockOf(alex()).finalDecision());
        assertFalse(decisions.blockOf(alex()).isLastWord());
        decisions.appeal(alex(), post, "Give it back");
    }

    private long decision(String kind) {
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, note, made_at) VALUES (?, 'alex', 'OTHER', 'Sells tickets', NOW(6))", kind);
        return jdbc.queryForObject("SELECT MAX(id) FROM decisions", Long.class);
    }

    @Test
    void aDecisionWithoutASubject_CannotBeAppealedAgainst() {
        long decision = block("NULL", "NULL");
        jdbc.update("UPDATE decisions SET moot_at = NOW(6), moot_reason = 'PARENT_FINAL'");
        assertEquals(State.MOOT, only().state());
        assertTrue(only().note().startsWith("Three administrators"));
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal(users.findByLogin("alex"), decision, "Still"));
    }

    @Test
    void appeals_ThatMakeNoSense_AreRefused() {
        long decision = block("NULL", "NULL");
        assertThrows(ResourceNotFoundException.class, () -> decisions.appeal(users.findByLogin("bob"), decision, "Not mine"));
        assertThrows(ResourceNotFoundException.class, () -> decisions.appeal(users.findByLogin("alex"), 404, "No such"));
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal(users.findByLogin("alex"), decision, " "));
        assertThrows(IllegalArgumentException.class, () -> decisions.appeal(users.findByLogin("alex"), decision, "x".repeat(1001)));
    }

    @Test
    void aDecisionOverturnedAlongWithAnother_ShowsTheSameAnswer() {
        long first = block("NULL", "NULL");
        long second = block("NULL", "NULL");
        decisions.appeal(users.findByLogin("alex"), second, "Wrong");
        jdbc.update("UPDATE appeals SET status = 'OVERTURNED', conclusion = 'A misunderstanding'");
        jdbc.update("UPDATE decisions SET overturned_by = (SELECT id FROM appeals) WHERE id IN (?, ?)", first, second);

        List<DecisionView> both = decisions.about("alex");
        assertTrue(both.stream().allMatch(decision -> decision.state() == State.MISTAKEN));
        assertEquals("A misunderstanding", both.get(0).appeals().getFirst().conclusion());
        assertNull(both.get(0).note());
        assertEquals("A misunderstanding", both.get(1).note());
    }

    @Test
    void whatAPermanentBlockCloses_CannotBeAppealedAgainst() {
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, note, post_text, made_at, restorable_until) "
                + "VALUES ('DELETE_POST', 'alex', 'SPAM', 'The same again', 'A joke', '2026-01-01', '2999-01-01')");
        long deletion = only().id();
        assertEquals("Spam: The same again", only().reason());
        long block = block("NULL", "NULL");
        jdbc.update("UPDATE decisions SET closed_with = ? WHERE id = ?", block, deletion);

        DecisionView closed = decisions.about("alex").getLast();
        assertEquals(DecisionView.State.FINAL, closed.state());
        assertEquals(3, closed.confirmed());
        assertEquals("Closed with the permanent block of the account: the decision is final.", closed.note());
        assertNull(closed.restorableUntil());
        assertEquals(DecisionView.State.APPEALABLE, only().state());
    }
}
