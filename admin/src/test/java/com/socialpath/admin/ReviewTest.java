package com.socialpath.admin;

import com.socialpath.admin.review.BlockPeriod;
import com.socialpath.admin.review.BlockReason;
import com.socialpath.admin.review.Decision;
import com.socialpath.admin.review.Grounds;
import com.socialpath.admin.review.Reason;
import com.socialpath.admin.review.ReviewService;
import com.socialpath.admin.review.SiteData;
import com.socialpath.admin.review.TaskDistributor;
import com.socialpath.admin.review.TaskView;
import com.socialpath.admin.review.UserRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** From a report to a decision, with the real SQL, where most of the rules are. */
class ReviewTest extends DatabaseTest {

    private static final Grounds DELETION = Grounds.of(Reason.SPAM, null);
    private static final Grounds BLOCK = Grounds.of(BlockReason.REPEATED, null);

    @Autowired
    private ReviewService review;
    @Autowired
    private TaskDistributor distributor;
    @Autowired
    private SiteData site;

    @BeforeEach
    void people() {
        List.of("alex", "bob", "carol", "ann", "ben").forEach(this::user);
    }

    private void appoint(String login) {
        appoint(login, "CODE");
    }

    private long post(String author) {
        return post(author, null);
    }

    private long post(String author, Long parent) {
        jdbc.update("INSERT INTO publications (author_login, parent_id, root_id, text, created_at) "
                + "VALUES (?, ?, ?, 'Text', NOW(6))", author, parent, parent);
        return jdbc.queryForObject("SELECT MAX(id) FROM publications", Long.class);
    }

    private void report(String reporter, long post) {
        jdbc.update("INSERT INTO reports (kind, publication_id, post_ref, parent_ref, user_login, reporter_login, reason, "
                + "comment, created_at) SELECT 'PUBLICATION', id, id, parent_id, author_login, ?, 'SPAM', 'Again', NOW(6) "
                + "FROM publications WHERE id = ?",
                reporter, post);
    }

    private void report(String reporter, String user) {
        jdbc.update("INSERT INTO reports (kind, user_login, reporter_login, reason, created_at) "
                + "VALUES ('USER', ?, ?, 'ABUSE', NOW(6))", user, reporter);
    }

    private Map<String, Object> onlyTask() {
        return jdbc.queryForMap("SELECT * FROM review_tasks");
    }

    private long taskId() {
        return (Long) onlyTask().get("id");
    }

    private void distribute() {
        distributor.distribute();
    }

    // ---------- distribution ----------

    @Test
    void reportsOfTheSameThing_ShareATask_UntilItIsClosed() {
        appoint("ann");
        long post = post("alex");
        report("bob", post);
        distribute();
        report("carol", post);
        distribute();
        assertEquals(2, review.openTasks("ann").getFirst().reports().size());

        review.decide("ann", taskId(), Decision.DISMISS, DELETION, null, null);
        report("ben", post);
        distribute();
        assertEquals(1, review.openTasks("ann").getFirst().reports().size());
    }

    @Test
    void tasks_AreSharedEvenly() {
        appoint("ann");
        appoint("ben");
        IntStream.range(0, 6).forEach(i -> report("bob", post("alex")));
        distribute();

        assertEquals(3, review.countOpenTasks("ann"));
        assertEquals(3, review.countOpenTasks("ben"));
    }

    @Test
    void aTask_WaitsUntilSomeoneCanTakeIt() {
        report("bob", "ann");
        report("ben", "ann");
        // Ann is who it is about, Ben is one of those who reported it.
        appoint("ann");
        appoint("ben");
        distribute();
        assertNull(onlyTask().get("assignee_login"));

        appoint("carol");
        distribute();
        assertEquals("carol", onlyTask().get("assignee_login"));
    }

    @Test
    void theTasksOfARemovedAdministrator_GoToTheOthers_ExceptTheClosedOnes() {
        appoint("ann");
        report("bob", post("alex"));
        distribute();
        review.decide("ann", taskId(), Decision.DISMISS, DELETION, null, null);
        report("bob", post("alex"));
        report("bob", post("alex"));
        distribute();

        appoint("ben");
        remove("ann");
        distribute();
        assertEquals(0, review.countOpenTasks("ann"));
        assertEquals(2, review.countOpenTasks("ben"));
        assertEquals("ann", jdbc.queryForObject("SELECT assignee_login FROM review_tasks WHERE status = 'DISMISSED'",
                String.class));

        remove("ben");
        distribute();
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM review_tasks WHERE status = 'OPEN' "
                + "AND assignee_login IS NULL", Integer.class));
    }

    @Test
    void anAdministrator_WhoReportsWhatTheyReview_LosesTheTask() {
        appoint("ann");
        long post = post("alex");
        report("bob", post);
        distribute();
        report("ann", post);
        distribute();
        assertNull(onlyTask().get("assignee_login"));
    }

    @Test
    void aPostDeletedMeanwhile_ClosesItsTask_AndItsNewReportsMakeNone() {
        appoint("ann");
        long post = post("alex");
        report("bob", post);
        distribute();
        report("carol", post);
        jdbc.update("DELETE FROM publications");
        assertEquals(List.of(), review.openTasks("ann"));

        distribute();
        assertEquals("GONE", onlyTask().get("status"));
    }

    @Test
    void severalRoundsAtOnce_MakeOneTask() {
        appoint("ann");
        long post = post("alex");
        List.of("bob", "carol", "ben").forEach(reporter -> report(reporter, post));
        IntStream.range(0, 4).mapToObj(i -> CompletableFuture.runAsync(this::distribute)).toList()
                .forEach(CompletableFuture::join);

        assertEquals("ann", onlyTask().get("assignee_login"));
        assertEquals(3, review.openTasks("ann").getFirst().reports().size());
    }

    private String outcomeFor(String reporter) {
        return jdbc.queryForObject("SELECT outcome FROM reports WHERE reporter_login = ?", String.class, reporter);
    }

    @Test
    void reports_AreClosedWithTheReason() {
        appoint("ann");
        long post = post("alex");
        long comment = post("carol", post);
        report("bob", comment);
        distribute();
        assertNull(outcomeFor("bob"));
        // Not made into a task yet when the whole thread goes.
        report("ben", comment);
        jdbc.update("CALL delete_thread(" + post + ")");
        distribute();
        assertEquals("PARENT_GONE", outcomeFor("bob"));
        assertEquals("PARENT_GONE", outcomeFor("ben"));

        jdbc.update("DELETE FROM reports");
        long own = post("alex");
        long under = post("carol", own);
        report("bob", under);
        distribute();
        jdbc.update("CALL delete_thread(" + under + ")");
        distribute();
        assertEquals("POST_GONE", outcomeFor("bob"));
    }

    @Test
    void reports_LearnWhatWasDecided() {
        appoint("ann");
        report("bob", post("alex"));
        distribute();
        review.decide("ann", review.openTasks("ann").getFirst().id(), Decision.DISMISS, DELETION, null, null);
        assertEquals("DISMISSED", outcomeFor("bob"));

        jdbc.update("DELETE FROM reports");
        long post = post("alex");
        report("bob", post);
        report("carol", post("ben", post));
        distribute();
        // Deleted from the user's page, not on the task: the comment goes along.
        review.deletePost("ann", post, DELETION);
        distribute();
        assertEquals("ACTION_TAKEN", outcomeFor("bob"));
        assertEquals("PARENT_GONE", outcomeFor("carol"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_login = 'carol' "
                + "AND report_id IS NOT NULL", Integer.class), "told once");
    }

    // ---------- decisions ----------

    @Test
    void aTask_ShowsWhatWasReported_AndWhere() {
        appoint("ann");
        long post = post("alex");
        long comment = post("carol", post);
        jdbc.update("INSERT INTO publication_media (publication_id, media_order, file_id) VALUES (?, 0, 'a.jpg')", comment);
        report("bob", comment);
        report("bob", "alex");
        distribute();

        List<TaskView> tasks = review.openTasks("ann");
        TaskView about = tasks.getFirst();
        assertEquals("carol", about.user().login());
        assertEquals("Comment on the page of alex", about.post().place());
        assertEquals("a.jpg", about.post().media().getFirst().id());
        assertEquals("Spam", about.reports().getFirst().reason());
        assertEquals("Again", about.reports().getFirst().comment());
        assertNull(tasks.get(1).post());
        assertEquals("Insults or threats", tasks.get(1).reports().getFirst().reason());
    }

    @Test
    void deleting_TakesThePostWithItsReplies_AndHidesTheFiles() {
        appoint("ann");
        long post = post("alex");
        long reply = post("carol", post);
        jdbc.update("INSERT INTO publication_media (publication_id, media_order, file_id) VALUES (?, 0, 'a.jpg'), (?, 0, 'b.mp4')",
                post, reply);
        report("bob", post);
        distribute();
        review.decide("ann", taskId(), Decision.DELETE, DELETION, null, null);

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM publications", Integer.class));
        assertEquals(List.of("a.jpg", "b.mp4"),
                jdbc.queryForList("SELECT file_id FROM deleted_files ORDER BY file_id", String.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM deleted_files WHERE expired", Integer.class));
        assertEquals("DELETED", onlyTask().get("status"));
        assertFalse(site.person("alex").orElseThrow().isBlocked());
    }

    @Test
    void blocking_DeletesThePost_AndCanBeLifted() {
        appoint("ann");
        report("bob", post("alex"));
        distribute();
        review.decide("ann", taskId(), Decision.BLOCK, DELETION, BlockPeriod.WEEK, BLOCK);

        assertEquals("BLOCKED", onlyTask().get("status"));
        assertTrue(site.latestPosts("alex", 10).isEmpty());
        assertTrue(site.person("alex").orElseThrow().isBlocked());
        assertFalse(site.person("alex").orElseThrow().isBlockedForever());
        review.block("ann", "alex", BlockPeriod.FOREVER, BLOCK);
        review.block("ann", "alex", BlockPeriod.DAY, BLOCK);
        assertTrue(site.person("alex").orElseThrow().isBlockedForever());
        review.unblock("ann", "alex");
        assertFalse(site.person("alex").orElseThrow().isBlocked());
    }

    @Test
    void aTask_IsDecidedOnce_AndOnlyByItsAdministrator() {
        appoint("ann");
        report("bob", "alex");
        distribute();
        appoint("ben");
        long task = taskId();

        assertThrows(ResponseStatusException.class, () -> review.decide("ben", task, Decision.DISMISS, DELETION, null, null));
        assertThrows(ResponseStatusException.class, () -> review.decide("ann", task, Decision.DELETE, DELETION, null, null));
        assertThrows(ResponseStatusException.class, () -> review.decide("ann", task, Decision.BLOCK, DELETION, null, BLOCK));
        assertEquals("OPEN", onlyTask().get("status"), "a refused decision changes nothing");
        review.decide("ann", task, Decision.DISMISS, DELETION, null, null);
        assertThrows(ResponseStatusException.class, () -> review.decide("ann", task, Decision.DISMISS, DELETION, null, null));
    }

    @Test
    void nobody_BlocksThemselves_OrSomeoneWhoIsNotThere() {
        assertThrows(ResponseStatusException.class, () -> review.block("ann", "ann", BlockPeriod.DAY, BLOCK));
        assertThrows(ResponseStatusException.class, () -> review.block("ann", "nobody", BlockPeriod.DAY, BLOCK));
    }

    @Test
    void theRecord_IsSeenBeforeDeciding() {
        appoint("ann");
        appoint("ben");
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, made_at) VALUES "
                + "('DELETE_POST', 'alex', 'SPAM', UTC_TIMESTAMP(6) - INTERVAL 1 YEAR), "
                + "('DELETE_POST', 'alex', 'SPAM', UTC_TIMESTAMP(6) - INTERVAL 70 DAY), "
                + "('DELETE_POST', 'bob', 'SPAM', UTC_TIMESTAMP(6))");
        review.deletePost("ann", post("alex"), DELETION);
        review.block("ann", "alex", BlockPeriod.DAY, BLOCK);
        report("bob", post("alex"));
        distribute();

        UserRecord record = review.recordOf("alex");
        assertEquals(List.of(3, 2, 1, 1), List.of(record.deletions(), record.recentDeletions(), record.blocks(), record.recentBlocks()));
        assertEquals(7, record.months().size());
        assertEquals(2, record.months().getLast().getTotal());
        String assignee = (String) onlyTask().get("assignee_login");
        assertEquals(record, review.openTasks(assignee).getFirst().record());
    }

    @Test
    void theBlockAndTheDeletion_HaveReasonsOfTheirOwn() {
        appoint("ann");
        report("bob", post("alex"));
        distribute();
        review.decide("ann", taskId(), Decision.BLOCK, Grounds.of(Reason.OTHER, "Sells tickets"), BlockPeriod.WEEK,
                Grounds.of(BlockReason.REPEATED, "The fifth time"));
        assertEquals(List.of("DELETE_POST OTHER Sells tickets", "BLOCK REPEATED The fifth time"),
                jdbc.queryForList("SELECT CONCAT_WS(' ', kind, reason, note) FROM decisions ORDER BY id", String.class));
        assertThrows(ResponseStatusException.class, () -> Grounds.of(BlockReason.OTHER, " "));
    }
}
