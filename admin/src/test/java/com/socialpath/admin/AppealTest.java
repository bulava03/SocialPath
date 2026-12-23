package com.socialpath.admin;

import com.socialpath.admin.review.AppealService;
import com.socialpath.admin.review.AppealView;
import com.socialpath.admin.review.BlockPeriod;
import com.socialpath.admin.review.Decision;
import com.socialpath.admin.review.DecisionStore;
import com.socialpath.admin.review.DecisionView;
import com.socialpath.admin.review.Reason;
import com.socialpath.admin.review.BlockReason;
import com.socialpath.admin.review.Grounds;
import com.socialpath.admin.review.ReviewService;
import com.socialpath.admin.review.SiteData;
import com.socialpath.admin.review.TaskDistributor;
import com.socialpath.admin.review.Verdict;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Appeals against decisions, in force and over, alone and in a chain. Ann decides, Ben considers. */
class AppealTest extends DatabaseTest {

    private static final Grounds DELETION = Grounds.of(Reason.SPAM, null);
    private static final Grounds BLOCK = Grounds.of(BlockReason.REPEATED, null);

    @Autowired
    private AppealService appeals;
    @Autowired
    private ReviewService review;
    @Autowired
    private DecisionStore decisions;
    @Autowired
    private TaskDistributor distributor;
    @Autowired
    private SiteData site;

    @BeforeEach
    void people() {
        List.of("alex", "bob", "ann", "ben").forEach(this::user);
        appoint("ann", "CODE");
    }

    private void block(BlockPeriod period) {
        review.block("ann", "alex", period, BLOCK);
    }

    private long latestDecision() {
        return decisions.about("alex").getFirst().id();
    }

    private DecisionView decision(long id) {
        return decisions.about("alex").stream().filter(each -> each.id() == id).findFirst().orElseThrow();
    }

    private void appeal(long decision) {
        jdbc.update("INSERT INTO appeals (decision_id, instance, text, created_at) "
                + "SELECT ?, COALESCE(MAX(instance), 1) + 1, 'It was a joke', NOW(6) FROM appeals WHERE decision_id = ?",
                decision, decision);
    }

    /** Lets Ben in, who gets the appeals: they are against Ann's decisions. */
    private AppealView atBens() {
        appoint("ben", "CODE");
        distributor.distribute();
        return appeals.openAppeals("ben").getFirst();
    }

    private boolean isBlocked() {
        return site.person("alex").orElseThrow().isBlocked();
    }

    @Test
    void anAppeal_IsNotGivenToWhoeverDecided_AndWaitsForAnother() {
        block(BlockPeriod.FOREVER);
        appeal(latestDecision());
        distributor.distribute();
        assertNull(jdbc.queryForMap("SELECT * FROM appeals").get("assignee_login"));

        assertEquals("It was a joke", atBens().text());
        assertEquals(0, appeals.countOpenAppeals("ann"));

        remove("ben");
        distributor.distribute();
        assertNull(jdbc.queryForMap("SELECT * FROM appeals").get("assignee_login"), "taken back from a removed one");
    }

    @Test
    void anAppeal_IsNotGivenToThoseWhoReportedTheCase() {
        jdbc.update("INSERT INTO reports (kind, user_login, reporter_login, reason, created_at) "
                + "VALUES ('USER', 'alex', 'ben', 'ABUSE', NOW(6))");
        distributor.distribute();
        review.decide("ann", jdbc.queryForObject("SELECT id FROM review_tasks", Long.class), Decision.BLOCK, DELETION, BlockPeriod.DAY, BLOCK);
        appeal(latestDecision());
        appoint("ben", "CODE");
        distributor.distribute();
        assertEquals(0, appeals.countOpenAppeals("ben"));
    }

    @Test
    void aMistakenBlock_IsLifted() {
        block(BlockPeriod.FOREVER);
        long decision = latestDecision();
        appeal(decision);
        AppealView appeal = atBens();
        assertTrue(appeal.decision().isInForce());
        appeals.answer("ben", appeal.id(), Verdict.OVERTURNED, "A misunderstanding", List.of());

        assertFalse(isBlocked());
        assertTrue(decision(decision).mistaken());
        assertEquals("A misunderstanding", decision(decision).appeals().getFirst().conclusion());
        assertEquals(0, appeals.countOpenAppeals("ben"));
    }

    @Test
    void aRightBlock_Stays() {
        block(BlockPeriod.FOREVER);
        appeal(latestDecision());
        appeals.answer("ben", atBens().id(), Verdict.UPHELD, "Those were threats", List.of());
        assertTrue(isBlocked());
        assertFalse(decision(latestDecision()).mistaken());
    }

    private List<String> told(String user) {
        return jdbc.queryForList("SELECT kind FROM notifications WHERE user_login = ? ORDER BY id", String.class, user);
    }

    @Test
    void theThirdInstance_GoesToAThirdAdministrator() {
        block(BlockPeriod.FOREVER);
        long decision = latestDecision();
        appeal(decision);
        appeals.answer("ben", atBens().id(), Verdict.UPHELD, "Those were threats", List.of());
        appeal(decision);
        distributor.distribute();
        assertEquals(0, appeals.countOpenAppeals("ann") + appeals.countOpenAppeals("ben"), "both have had their say");

        user("carol");
        appoint("carol", "CODE");
        distributor.distribute();
        AppealView last = appeals.openAppeals("carol").getFirst();
        assertEquals(3, last.instance());
        assertEquals("Those were threats", last.decision().appeals().getFirst().conclusion());
        appeals.answer("carol", last.id(), Verdict.OVERTURNED, "No, a joke", List.of());
        assertFalse(isBlocked());
        assertEquals(List.of("BLOCKED", "APPEAL_REJECTED", "APPEAL_ACCEPTED"), told("alex"));
    }

    @Test
    void lifting_IsTold_OnlyWhenThereWasSomethingToLift() {
        review.unblock("ann", "alex");
        block(BlockPeriod.DAY);
        review.unblock("ann", "alex");
        assertEquals(List.of("BLOCKED", "UNBLOCKED"), told("alex"));
    }

    @Test
    void aBlockThatIsOver_OrLifted_IsStillConsidered() {
        block(BlockPeriod.DAY);
        long over = latestDecision();
        clock.move(Duration.ofDays(2));
        block(BlockPeriod.FOREVER);
        long lifted = latestDecision();
        appeal(lifted);
        review.unblock("ann", "alex");
        // Appealed against only now, when it is over.
        appeal(over);
        AppealView first = atBens();
        assertEquals(2, appeals.countOpenAppeals("ben"));
        assertEquals(lifted, first.decision().id());
        assertFalse(first.decision().isInForce());

        for (AppealView each : appeals.openAppeals("ben")) {
            appeals.answer("ben", each.id(), Verdict.OVERTURNED, "Should not have happened", List.of());
        }
        assertTrue(decision(over).mistaken() && decision(lifted).mistaken());
        assertNull(decision(over).liftedAt(), "it ran out by itself, and that does not change");
        assertFalse(isBlocked());
    }

    @Test
    void overturningOneBlock_LeavesTheOthersInForce() {
        block(BlockPeriod.FOREVER);
        long first = latestDecision();
        block(BlockPeriod.WEEK);
        appeal(first);
        appeals.answer("ben", atBens().id(), Verdict.OVERTURNED, "Too much", List.of());

        assertTrue(isBlocked());
        assertFalse(site.person("alex").orElseThrow().isBlockedForever());
    }

    @Test
    void theWholeCase_IsSeen_AndCanBeOverturnedTogether() {
        jdbc.update("INSERT INTO publications (author_login, text, created_at) VALUES ('alex', 'A joke', NOW(6))");
        jdbc.update("INSERT INTO reports (kind, publication_id, user_login, reporter_login, reason, comment, created_at) "
                + "SELECT 'PUBLICATION', id, 'alex', 'bob', 'ABUSE', 'Rude', NOW(6) FROM publications");
        distributor.distribute();
        review.decide("ann", jdbc.queryForObject("SELECT id FROM review_tasks", Long.class), Decision.BLOCK, DELETION, BlockPeriod.FOREVER, BLOCK);
        long block = latestDecision();
        appeal(block);

        AppealView appeal = atBens();
        assertEquals("Rude", appeal.reports().getFirst().comment());
        DecisionView deletion = appeal.related().getFirst();
        assertEquals("A joke", deletion.postText());
        assertEquals(appeal.decision().taskId(), deletion.taskId());

        // One of the other decisions is Ben's own: that is for somebody else to judge.
        review.block("ben", "alex", BlockPeriod.DAY, BLOCK);
        long bens = latestDecision();
        appeals.answer("ben", appeal.id(), Verdict.OVERTURNED, "It was a joke indeed", List.of(deletion.id(), bens));
        assertTrue(decision(block).mistaken() && decision(deletion.id()).mistaken());
        assertFalse(decision(bens).mistaken());
    }

    @Test
    void everythingIsWrittenDown() {
        jdbc.update("INSERT INTO reports (kind, user_login, reporter_login, reason, created_at) "
                + "VALUES ('USER', 'alex', 'bob', 'ABUSE', NOW(6))");
        distributor.distribute();
        long task = jdbc.queryForObject("SELECT id FROM review_tasks", Long.class);
        review.decide("ann", task, Decision.BLOCK, DELETION, BlockPeriod.WEEK, BLOCK);
        review.unblock("ann", "alex");
        appeal(latestDecision());
        appeals.answer("ben", atBens().id(), Verdict.UPHELD, "Right", List.of());

        assertEquals(List.of("ann BLOCK alex WEEK", "ann UNBLOCK alex", "ben UPHOLD alex ann Right"),
                jdbc.queryForList("""
                        SELECT CONCAT_WS(' ', actor, action, details->>'$.user', details->>'$.period',
                            details->>'$.decidedBy', details->>'$.conclusion')
                        FROM log_outbox WHERE journal = 'ADMIN_ACTIONS' ORDER BY id
                        """, String.class));
        assertEquals(List.of("ASSIGN task ann", "ASSIGN appeal ben"), jdbc.queryForList("""
                SELECT CONCAT_WS(' ', action, IF(details->>'$.task' IS NULL, 'appeal', 'task'), details->>'$.to')
                FROM log_outbox WHERE journal = 'TASK_ASSIGNMENTS' ORDER BY id
                """, String.class));
    }

    @Test
    void aRefusedDecision_LeavesNoTrace() {
        jdbc.update("DELETE FROM log_outbox");
        assertThrows(ResponseStatusException.class, () -> review.block("ann", "nobody", BlockPeriod.DAY, BLOCK));
        assertThrows(ResponseStatusException.class, () -> review.decide("ann", 404, Decision.DISMISS, DELETION, null, null));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM log_outbox", Integer.class));
    }

    @Test
    void decisionsAboutOthers_AreNotTouched() {
        review.block("ann", "bob", BlockPeriod.FOREVER, BLOCK);
        long bobs = decisions.about("bob").getFirst().id();
        block(BlockPeriod.FOREVER);
        appeal(latestDecision());
        appeals.answer("ben", atBens().id(), Verdict.OVERTURNED, "Mistaken", List.of(bobs));
        assertTrue(site.person("bob").orElseThrow().isBlocked());
    }

    @Test
    void anAppeal_IsAnsweredOnce_ByItsAdministrator_WithAConclusion() {
        block(BlockPeriod.FOREVER);
        appeal(latestDecision());
        long appeal = atBens().id();
        assertThrows(ResponseStatusException.class,
                () -> appeals.answer("ann", appeal, Verdict.UPHELD, "I was right", List.of()));
        assertThrows(ResponseStatusException.class, () -> appeals.answer("ben", appeal, Verdict.UPHELD, "  ", List.of()));
        appeals.answer("ben", appeal, Verdict.UPHELD, "Right", List.of());
        assertThrows(ResponseStatusException.class,
                () -> appeals.answer("ben", appeal, Verdict.OVERTURNED, "Changed my mind", List.of()));
    }
}
