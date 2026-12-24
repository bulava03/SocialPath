package com.socialpath.admin;

import com.socialpath.admin.review.AppealService;
import com.socialpath.admin.review.BlockPeriod;
import com.socialpath.admin.review.BlockReason;
import com.socialpath.admin.review.DecisionStore;
import com.socialpath.admin.review.DecisionView;
import com.socialpath.admin.review.DeletedPostsCleaner;
import com.socialpath.admin.review.Grounds;
import com.socialpath.admin.review.Reason;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Putting back posts deleted by mistake, for half a year; Ann deletes, Ben considers appeals. */
class RestoreTest extends DatabaseTest {

    private static final Grounds DELETION = Grounds.of(Reason.SPAM, null);
    private static final Grounds BLOCK = Grounds.of(BlockReason.REPEATED, null);

    private static final String ALL = "SELECT * FROM publications ORDER BY id";
    private static final String MEDIA = "SELECT * FROM publication_media ORDER BY publication_id, media_order";

    @Autowired
    private ReviewService review;
    @Autowired
    private AppealService appeals;
    @Autowired
    private DecisionStore decisions;
    @Autowired
    private SiteData site;
    @Autowired
    private TaskDistributor distributor;
    @Autowired
    private DeletedPostsCleaner cleaner;

    private long post;
    private long comment;
    private long reply;

    @BeforeEach
    void aThread() {
        List.of("alex", "bob", "ann", "ben").forEach(this::user);
        appoint("ann", "CODE");
        post = add("alex", null, null);
        comment = add("bob", post, post);
        reply = add("alex", comment, post);
        add("bob", post, post);
        jdbc.update("INSERT INTO publication_media (publication_id, media_order, file_id) "
                + "VALUES (?, 0, 'a.jpg'), (?, 1, 'b.jpg'), (?, 0, 'c.mp4')", post, post, reply);
    }

    private long add(String author, Long parent, Long root) {
        jdbc.update("INSERT INTO publications (author_login, parent_id, root_id, text, created_at) "
                + "VALUES (?, ?, ?, 'Text', '2026-01-02 03:04:05.678901')", author, parent, root);
        return jdbc.queryForObject("SELECT MAX(id) FROM publications", Long.class);
    }

    private int count(String from) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + from, Integer.class);
    }

    private long delete(long id) {
        String author = jdbc.queryForObject("SELECT author_login FROM publications WHERE id = ?", String.class, id);
        review.deletePost("ann", id, DELETION);
        return decisions.about(author).getFirst().id();
    }

    private void appeal(long decision) {
        jdbc.update("INSERT INTO appeals (decision_id, instance, text, created_at) "
                + "SELECT ?, COALESCE(MAX(instance), 1) + 1, 'It was a joke', NOW(6) FROM appeals WHERE decision_id = ?",
                decision, decision);
        appoint("ben", "CODE");
        distributor.distribute();
    }

    private void overturn(List<Long> also) {
        appeals.answer("ben", appeals.openAppeals("ben").getFirst().id(), Verdict.OVERTURNED, "A joke indeed", also);
    }

    private DecisionView decision(String user, long id) {
        return decisions.about(user).stream().filter(each -> each.id() == id).findFirst().orElseThrow();
    }

    @Test
    void theReactions_ReturnWithTheThread() {
        jdbc.update("INSERT INTO publication_reactions (publication_id, user_login, kind) "
                + "VALUES (?, 'bob', 'LIKE'), (?, 'ann', 'WOW'), (?, 'ben', 'SAD')", post, post, reply);
        jdbc.update("INSERT INTO publication_reaction_totals VALUES (?, 'LOVE', 5)", comment);
        String reactions = "SELECT * FROM publication_reactions ORDER BY id";
        List<Map<String, Object>> before = jdbc.queryForList(reactions);
        long decision = delete(post);
        assertEquals(0, count("publication_reactions") + count("publication_reaction_totals"));
        assertTrue(review.restorePost("ann", "alex", decision));
        assertEquals(before, jdbc.queryForList(reactions));
        assertEquals(5, jdbc.queryForObject("SELECT total FROM publication_reaction_totals", Integer.class));
    }

    @Test
    void theNamesOfThoseWhoReacted_AreForgotten_WhileThePostIsKeptAside() {
        jdbc.update("INSERT INTO publication_reactions (publication_id, user_login, kind) "
                + "VALUES (?, 'bob', 'LIKE'), (?, 'ann', 'LIKE')", post, post);
        long decision = delete(post);
        jdbc.update("CALL forget_reactions(NOW(6))");
        assertEquals(0, count("deleted_publication_reactions"));
        assertTrue(review.restorePost("ann", "alex", decision));
        assertEquals(2, jdbc.queryForObject("SELECT total FROM publication_reaction_totals", Integer.class));
    }

    @Test
    void aRestoredThread_IsExactlyAsItWas() {
        List<Map<String, Object>> before = jdbc.queryForList(ALL);
        List<Map<String, Object>> media = jdbc.queryForList(MEDIA);
        long decision = delete(post);
        assertEquals(0, count("publications"));
        assertEquals(3, count("deleted_files"));
        assertEquals(List.of("a.jpg", "b.jpg"),
                decision("alex", decision).media().stream().map(file -> file.id()).toList());

        assertTrue(review.restorePost("ann", "alex", decision));
        assertEquals(before, jdbc.queryForList(ALL));
        assertEquals(media, jdbc.queryForList(MEDIA));
        assertEquals(0, count("deleted_files") + count("deleted_publications") + count("deleted_publication_media"));
        assertEquals(List.of("alex POST_DELETED", "alex POST_RESTORED"),
                jdbc.queryForList("SELECT CONCAT(user_login, ' ', kind) FROM notifications ORDER BY id", String.class));
        assertFalse(decision("alex", decision).isRestorable());
        assertNotNull(decision("alex", decision).liftedAt());
        assertThrows(ResponseStatusException.class, () -> review.restorePost("ann", "alex", decision));
    }

    @Test
    void aSatisfiedAppeal_RestoresThePost_AndARejectedOneDoesNot() {
        long first = delete(post);
        appeal(first);
        assertTrue(appeals.openAppeals("ben").getFirst().decision().isInForce());
        appeals.answer("ben", appeals.openAppeals("ben").getFirst().id(), Verdict.UPHELD, "Spam indeed", List.of());
        assertEquals(0, count("publications"));

        long another = delete(add("alex", null, null));
        appeal(another);
        overturn(List.of());
        assertEquals(1, count("publications"));
        assertTrue(decision("alex", another).mistaken());
    }

    @Test
    void aCommentAndItsPost_DeletedOneAfterTheOther_AreRestoredTogether() {
        List<Map<String, Object>> before = jdbc.queryForList(ALL);
        long small = delete(reply);
        long large = delete(post);
        // The reply cannot return before the post it is under.
        assertFalse(review.restorePost("ann", "alex", small));
        assertTrue(decision("alex", small).isRestorable());

        appeal(small);
        overturn(List.of(large));
        assertEquals(before, jdbc.queryForList(ALL));
    }

    @Test
    void whenThePostAboveIsGone_TheAppealIsClosed_AndTheTextGoesWhenItsTimeComes() {
        long decision = delete(comment);
        appeal(decision);
        cleaner.closeMoot();
        assertEquals(1, appeals.countOpenAppeals("ben"));

        jdbc.update("CALL delete_thread(" + post + ")");
        cleaner.closeMoot();
        assertEquals(0, appeals.countOpenAppeals("ben"));
        assertEquals("CLOSED", jdbc.queryForObject("SELECT status FROM appeals", String.class));
        assertEquals(1, count("notifications WHERE user_login = 'bob' AND kind = 'APPEAL_CLOSED'"));
        assertTrue(decision("bob", decision).moot());
        assertFalse(decision("bob", decision).isRestorable());
        cleaner.clean();
        assertEquals("Text", decision("bob", decision).postText());
        clock.move(Duration.ofDays(190));
        cleaner.clean();
        assertNull(decision("bob", decision).postText());
        assertEquals(0, count("deleted_publications"));
        assertEquals(List.of("decision", "appeal"), jdbc.queryForList("""
                SELECT IF(details->>'$.appeal' IS NULL, 'decision', 'appeal') FROM log_outbox WHERE action = 'CLOSE'
                    AND details->>'$.reason' = 'PARENT_GONE' ORDER BY id
                """, String.class));
    }

    @Test
    void whileThePostAboveCanComeBack_TheAppealWaits_AndIsClosedWithTheWholeChain() {
        long small = delete(reply);
        long middle = delete(comment);
        long large = delete(post);
        appeal(small);
        cleaner.closeMoot();
        assertFalse(decision("alex", small).moot());

        // The post itself is nobody's reply: its own text stays for an appeal.
        clock.move(Duration.ofDays(190));
        cleaner.clean();
        cleaner.closeMoot();
        assertEquals("PARENT_EXPIRED", reasonOf(middle));
        assertEquals("PARENT_EXPIRED", reasonOf(small));
        assertFalse(decision("alex", large).moot());
        assertEquals("Text", decision("alex", large).postText());
        assertEquals(0, count("appeals WHERE status = 'OPEN'"));
    }

    private String reasonOf(long decision) {
        return jdbc.queryForObject("SELECT moot_reason FROM decisions WHERE id = ?", String.class, decision);
    }

    /** Has a decision confirmed by two more administrators. */
    private void makeFinal(long decision) {
        jdbc.update("INSERT INTO appeals (decision_id, instance, text, created_at, status, conclusion, closed_at) "
                + "VALUES (?, 2, 'No', NOW(6), 'UPHELD', 'Yes', NOW(6)), (?, 3, 'No', NOW(6), 'UPHELD', 'Yes', NOW(6))",
                decision, decision);
    }

    @Test
    void whenThePostAboveIsDeletedByAFinalDecision_TheAppealIsClosed() {
        long small = delete(reply);
        long large = delete(post);
        appeal(small);
        cleaner.closeMoot();
        assertEquals(1, appeals.countOpenAppeals("ben"));

        makeFinal(large);
        cleaner.closeMoot();
        assertEquals("PARENT_FINAL", reasonOf(small));
        assertEquals(0, appeals.countOpenAppeals("ben"));
        assertFalse(decision("alex", large).isRestorable());
        assertThrows(ResponseStatusException.class, () -> review.restorePost("ann", "alex", large));
    }

    @Test
    void theWholeChain_IsClosed_WhenItsTopIsGone() {
        long small = delete(reply);
        long middle = delete(comment);
        jdbc.update("CALL delete_thread(" + post + ")");
        cleaner.closeMoot();
        assertTrue(decision("bob", middle).moot() && decision("alex", small).moot());
        assertEquals("PARENT_GONE", reasonOf(small));
    }

    @Test
    void aBlock_FromTheSameCase_IsStillAppealedAgainst() {
        delete(comment);
        review.block("ann", "bob", BlockPeriod.FOREVER, BLOCK);
        appeal(decisions.about("bob").getFirst().id());
        jdbc.update("CALL delete_thread(" + post + ")");
        cleaner.closeMoot();
        assertEquals(1, appeals.countOpenAppeals("ben"));
    }

    @Test
    void afterHalfAYear_ThePostIsDeletedForGood() {
        long decision = delete(post);
        clock.move(Duration.ofDays(170));
        cleaner.clean();
        assertTrue(decision("alex", decision).isRestorable());

        clock.move(Duration.ofDays(20));
        cleaner.clean();
        assertFalse(decision("alex", decision).isRestorable());
        assertEquals(0, count("deleted_publications") + count("deleted_publication_media"));
        assertEquals(3, count("deleted_files WHERE expired"));
        assertThrows(ResponseStatusException.class, () -> review.restorePost("ann", "alex", decision));
        assertEquals(0, count("log_outbox WHERE details LIKE '%Text%'"), "nor is the text left in the log");

        // The text stays while the decision can be appealed against, and until the answer.
        assertEquals("Text", decision("alex", decision).postText());
        appeal(decision);
        cleaner.clean();
        assertEquals("Text", appeals.openAppeals("ben").getFirst().decision().postText());
        overturn(List.of());
        cleaner.clean();
        assertNull(decision("alex", decision).postText());
        assertTrue(decision("alex", decision).mistaken());
    }

    @Test
    void anOpenAppeal_KeepsThePost_UntilItIsAnswered() {
        long decision = delete(post);
        clock.move(Duration.ofDays(180));
        appeal(decision);
        clock.move(Duration.ofDays(20));
        cleaner.clean();
        assertTrue(decision("alex", decision).isRestorable());
        overturn(List.of());
        assertEquals(4, count("publications"));
    }

    @Test
    void aVeryDeepThread_IsKeptWhole() {
        long parent = post;
        for (int i = 0; i < 1100; i++) {
            parent = add("bob", parent, post);
        }
        long decision = delete(post);
        assertEquals(1104, count("deleted_publications"));
        assertTrue(review.restorePost("ann", "alex", decision));
        assertEquals(1104, count("publications"));
        // Too deep for the cleaning between the tests.
        delete(post);
    }

    @Test
    void someoneElsesDecision_IsNotFound() {
        long decision = delete(post);
        assertThrows(ResponseStatusException.class, () -> review.restorePost("ann", "bob", decision));
    }

    @Test
    void aPermanentBlock_TakesEverythingAway_AndGivesItBackWhenMistaken() {
        long bobs = add("bob", null, null);
        add("alex", bobs, bobs);
        List<Map<String, Object>> before = jdbc.queryForList(ALL);
        long deletion = delete(reply);
        appeal(deletion);

        review.block("ann", "alex", BlockPeriod.FOREVER, BLOCK);
        assertEquals(List.of(bobs), jdbc.queryForList("SELECT id FROM publications", Long.class));
        assertTrue(decision("alex", deletion).isFinal());
        assertTrue(appeals.openAppeals("ben").isEmpty(), "the appeal is closed with the block");
        assertThrows(ResponseStatusException.class, () -> review.restorePost("ann", "alex", deletion));

        long block = decisions.about("alex").getFirst().id();
        appeal(block);
        overturn(List.of(deletion));
        assertFalse(site.person("alex").orElseThrow().isBlocked());
        assertEquals(before, jdbc.queryForList(ALL));
        assertFalse(decision("alex", deletion).isClosed());
    }

    @Test
    void whenAPermanentBlockIsLifted_ItsClosedAppealsGoOn() {
        long deletion = delete(post);
        appeal(deletion);
        review.block("ann", "alex", BlockPeriod.FOREVER, BLOCK);
        review.unblock("ann", "alex");
        distributor.distribute();
        assertEquals(deletion, appeals.openAppeals("ben").getFirst().decision().id());
    }

    @Test
    void anUnblockedPersonsComments_ReturnWithThePostTheyAreUnder() {
        List<Map<String, Object>> before = jdbc.queryForList(ALL);
        review.block("ann", "bob", BlockPeriod.FOREVER, BLOCK);
        long deletion = delete(post);
        review.unblock("ann", "bob");
        assertEquals(0, count("publications"));
        assertTrue(review.restorePost("ann", "alex", deletion));
        assertEquals(before, jdbc.queryForList(ALL));
    }

    @Test
    void twoPermanentBlocks_BothHaveToGo() {
        review.block("ann", "alex", BlockPeriod.FOREVER, BLOCK);
        long first = decisions.about("alex").getFirst().id();
        review.block("ann", "alex", BlockPeriod.FOREVER, BLOCK);
        long second = decisions.about("alex").getFirst().id();
        assertFalse(decision("alex", first).isFinal(), "it can still be appealed against");
        appeal(second);
        overturn(List.of());
        assertTrue(site.person("alex").orElseThrow().isBlockedForever());
        assertEquals(0, count("publications"), "the posts wait for the other block");
        appeal(first);
        overturn(List.of());
        assertEquals(4, count("publications"));
    }
}
