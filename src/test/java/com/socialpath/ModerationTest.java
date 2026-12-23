package com.socialpath;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.dto.response.ReviewTaskView;
import com.socialpath.entity.BlockPeriod;
import com.socialpath.entity.Publication;
import com.socialpath.entity.Report.Reason;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.repository.SiteAdminRepository;
import com.socialpath.repository.UserRepository;
import com.socialpath.service.CommentsService;
import com.socialpath.service.ModerationService;
import com.socialpath.service.ModerationService.Decision;
import com.socialpath.service.SessionService;
import com.socialpath.service.TaskDistributor;
import com.socialpath.service.impl.ModerationServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reports, their distribution among administrators and the decisions, with
 * the real SQL: the rules live in the unique keys, the generated columns and
 * the queries.
 */
@Import({ModerationServiceImpl.class, TaskDistributor.class})
class ModerationTest extends MySqlRepositoryTest {

    private static final ReportForm SPAM = new ReportForm(Reason.SPAM, null);

    @MockitoBean
    private CommentsService commentsService;
    @MockitoBean
    private SessionService sessionService;

    @Autowired
    private ModerationService moderation;
    @Autowired
    private TaskDistributor distributor;
    @Autowired
    private SiteAdminRepository siteAdmins;
    @Autowired
    private UserRepository users;
    @Autowired
    private EntityManager entities;

    @BeforeEach
    void setUp() {
        List.of("alex", "bob", "carol", "ann", "ben").forEach(this::user);
    }

    private void appoint(String login) {
        jdbc.update("""
                INSERT INTO site_admins (login, appointed_at) VALUES (?, UTC_TIMESTAMP(6))
                ON DUPLICATE KEY UPDATE appointed_at = UTC_TIMESTAMP(6)
                """, login);
    }

    private void remove(String login) {
        jdbc.update("UPDATE site_admins SET removed_at = UTC_TIMESTAMP(6) WHERE login = ?", login);
    }

    private long post(String author) {
        jdbc.update("INSERT INTO publications (author_login, text, created_at) VALUES (?, 'Text', NOW(6))", author);
        long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        Publication post = new Publication();
        post.setId(id);
        post.setAuthorId(author);
        when(commentsService.findById(id)).thenReturn(post);
        return id;
    }

    private void deletePost(long id) {
        jdbc.update("DELETE FROM publications WHERE id = ?", id);
    }

    private void distribute() {
        distributor.distribute();
        // Entities read before the statements would hide what those changed.
        entities.clear();
    }

    private Map<String, Object> onlyTask() {
        return jdbc.queryForMap("SELECT * FROM review_tasks");
    }

    private long taskId() {
        return (Long) onlyTask().get("id");
    }

    // ---------- administrators ----------

    @Test
    void anAdmin_IsActive_UntilRemoved_AndAfterBeingAppointedAgain() {
        assertFalse(siteAdmins.existsByLoginAndActiveTrue("ann"));
        appoint("ann");
        assertTrue(siteAdmins.existsByLoginAndActiveTrue("ann"));
        remove("ann");
        assertFalse(siteAdmins.existsByLoginAndActiveTrue("ann"));
        appoint("ann");
        assertTrue(siteAdmins.existsByLoginAndActiveTrue("ann"));
        assertNotNull(jdbc.queryForObject("SELECT removed_at FROM site_admins", java.time.LocalDateTime.class));
    }

    // ---------- reporting ----------

    @Test
    void reportsOfTheSamePost_ShareATask() {
        long post = post("alex");

        moderation.reportPublication("bob", post, SPAM);
        moderation.reportPublication("carol", post, new ReportForm(Reason.OTHER, "  Look at this  "));

        assertEquals("alex", onlyTask().get("user_login"));
        assertEquals(List.of("Look at this"),
                jdbc.queryForList("SELECT comment FROM reports WHERE comment IS NOT NULL", String.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM reports", Integer.class));
    }

    @Test
    void aPost_IsReportedByAPersonOnce_EvenAfterTheReview() {
        appoint("ann");
        long post = post("alex");
        moderation.reportPublication("bob", post, SPAM);
        assertThrows(IllegalArgumentException.class, () -> moderation.reportPublication("bob", post, SPAM));

        distribute();
        moderation.decide("ann", taskId(), Decision.DISMISS, null);
        assertThrows(IllegalArgumentException.class, () -> moderation.reportPublication("bob", post, SPAM));

        moderation.reportPublication("carol", post, SPAM);
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM review_tasks", Integer.class));
    }

    @Test
    void aUser_IsReportedAgain_OnlyAfterTheReview() {
        appoint("ann");
        moderation.reportUser("bob", "alex", SPAM);
        assertThrows(IllegalArgumentException.class, () -> moderation.reportUser("bob", "alex", SPAM));

        distribute();
        moderation.decide("ann", taskId(), Decision.DISMISS, null);
        moderation.reportUser("bob", "alex", SPAM);
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM review_tasks", Integer.class));
    }

    @Test
    void reports_ThatMakeNoSense_AreRefused() {
        long post = post("alex");
        assertThrows(IllegalArgumentException.class, () -> moderation.reportPublication("alex", post, SPAM));
        assertThrows(IllegalArgumentException.class, () -> moderation.reportUser("alex", "alex", SPAM));
        assertThrows(IllegalArgumentException.class,
                () -> moderation.reportUser("bob", "alex", new ReportForm(null, "Why not")));
        assertThrows(IllegalArgumentException.class,
                () -> moderation.reportUser("bob", "alex", new ReportForm(Reason.OTHER, " ")));
        assertThrows(IllegalArgumentException.class,
                () -> moderation.reportUser("bob", "alex", new ReportForm(Reason.SPAM, "x".repeat(501))));
        assertThrows(ResourceNotFoundException.class, () -> moderation.reportUser("bob", "nobody", SPAM));
        assertThrows(ResourceNotFoundException.class, () -> moderation.reportPublication("bob", 404L, SPAM));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM review_tasks", Integer.class));
    }

    // ---------- distribution ----------

    @Test
    void tasks_AreSharedEvenly() {
        appoint("ann");
        appoint("ben");
        for (int i = 0; i < 6; i++) {
            moderation.reportPublication("bob", post("alex"), SPAM);
        }
        distribute();

        assertEquals(3, moderation.countOpenTasks("ann"));
        assertEquals(3, moderation.countOpenTasks("ben"));
    }

    @Test
    void aTask_WaitsUntilSomeoneCanTakeIt() {
        moderation.reportUser("bob", "ann", SPAM);
        moderation.reportUser("ben", "ann", SPAM);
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
    void theTasksOfARemovedAdmin_GoToTheOthers_ExceptTheClosedOnes() {
        appoint("ann");
        long closed = post("alex");
        moderation.reportPublication("bob", closed, SPAM);
        distribute();
        moderation.decide("ann", taskId(), Decision.DISMISS, null);
        moderation.reportPublication("bob", post("alex"), SPAM);
        moderation.reportPublication("bob", post("alex"), SPAM);
        distribute();
        assertEquals(2, moderation.countOpenTasks("ann"));

        appoint("ben");
        remove("ann");
        distribute();

        assertEquals(0, moderation.countOpenTasks("ann"));
        assertEquals(2, moderation.countOpenTasks("ben"));
        assertEquals(List.of("ann"), jdbc.queryForList(
                "SELECT assignee_login FROM review_tasks WHERE status = 'DISMISSED'", String.class));
    }

    @Test
    void theTasksOfTheLastAdmin_WaitForTheNextOne() {
        appoint("ann");
        moderation.reportUser("bob", "alex", SPAM);
        distribute();
        remove("ann");
        distribute();
        assertNull(onlyTask().get("assignee_login"));

        appoint("ann");
        distribute();
        assertEquals("ann", onlyTask().get("assignee_login"));
    }

    @Test
    void anAdmin_WhoReportsWhatTheyReview_LosesTheTask() {
        appoint("ann");
        long post = post("alex");
        moderation.reportPublication("bob", post, SPAM);
        distribute();
        moderation.reportPublication("ann", post, SPAM);
        distribute();
        assertNull(onlyTask().get("assignee_login"));
    }

    @Test
    void aTask_AboutAPostDeletedMeanwhile_IsClosed() {
        appoint("ann");
        long post = post("alex");
        moderation.reportPublication("bob", post, SPAM);
        distribute();
        deletePost(post);
        entities.clear();
        assertEquals(0, moderation.countOpenTasks("ann"));

        distribute();
        assertEquals("GONE", onlyTask().get("status"));
    }

    // ---------- decisions ----------

    @Test
    void openTasks_ShowWhatWasReported_AndNotByWhom() {
        appoint("ann");
        moderation.reportUser("bob", "alex", new ReportForm(Reason.ABUSE, "Rude"));
        distribute();

        ReviewTaskView task = moderation.openTasks("ann").getFirst();
        assertEquals("alex", task.user().getLogin());
        assertNull(task.publication());
        assertEquals("Insults or threats", task.reports().getFirst().reason());
        assertEquals("Rude", task.reports().getFirst().comment());
        assertEquals(List.of(), moderation.openTasks("ben"));
    }

    @Test
    void deleting_ClosesTheTask() {
        appoint("ann");
        long post = post("alex");
        moderation.reportPublication("bob", post, SPAM);
        distribute();
        moderation.decide("ann", taskId(), Decision.DELETE, null);

        verify(commentsService).deleteReported(post);
        assertEquals("DELETED", onlyTask().get("status"));
        assertNull(users.findByLogin("alex").getBan());
    }

    @Test
    void blocking_DeletesThePost_AndSignsTheUserOut() {
        appoint("ann");
        long post = post("alex");
        moderation.reportPublication("bob", post, SPAM);
        distribute();
        moderation.decide("ann", taskId(), Decision.BLOCK, BlockPeriod.WEEK);
        entities.clear();

        verify(commentsService).deleteReported(post);
        verify(sessionService).endAll("alex");
        assertEquals("BLOCKED", onlyTask().get("status"));
        assertTrue(users.findByLogin("alex").isBlocked());
        assertFalse(users.findByLogin("alex").isBlockedForever());

        moderation.unblock("ann", "alex");
        entities.clear();
        assertFalse(users.findByLogin("alex").isBlocked());
    }

    @Test
    void savingAProfile_ReadBeforeTheBlock_DoesNotLiftIt() {
        appoint("ann");
        var stale = users.findByLogin("alex");
        entities.detach(stale);
        moderation.block("ann", "alex", BlockPeriod.FOREVER);
        stale.setCity("Springfield");
        users.saveAndFlush(stale);
        entities.clear();

        assertEquals("Springfield", users.findByLogin("alex").getCity());
        assertTrue(users.findByLogin("alex").isBlockedForever());
    }

    @Test
    void aTask_IsDecidedOnce_AndOnlyByItsAdmin() {
        appoint("ann");
        moderation.reportUser("bob", "alex", SPAM);
        distribute();
        appoint("ben");
        long task = taskId();

        assertThrows(ForbiddenOperationException.class, () -> moderation.decide("ben", task, Decision.DISMISS, null));
        assertThrows(ForbiddenOperationException.class, () -> moderation.decide("bob", task, Decision.DISMISS, null));
        assertThrows(IllegalArgumentException.class, () -> moderation.decide("ann", task, Decision.DELETE, null));
        moderation.decide("ann", task, Decision.DISMISS, null);
        assertThrows(ForbiddenOperationException.class, () -> moderation.decide("ann", task, Decision.DISMISS, null));
    }

    @Test
    void aRemovedAdmin_CanDoNothing_AtOnce() {
        appoint("ann");
        moderation.reportUser("bob", "alex", SPAM);
        distribute();
        remove("ann");
        long task = taskId();

        assertThrows(ForbiddenOperationException.class, () -> moderation.decide("ann", task, Decision.DISMISS, null));
        assertThrows(ForbiddenOperationException.class, () -> moderation.block("ann", "alex", BlockPeriod.DAY));
        assertThrows(ForbiddenOperationException.class, () -> moderation.unblock("ann", "alex"));
    }

    @Test
    void admins_CannotBlockEachOther() {
        appoint("ann");
        appoint("ben");
        assertThrows(ForbiddenOperationException.class, () -> moderation.block("ann", "ben", BlockPeriod.DAY));
        assertThrows(ForbiddenOperationException.class, () -> moderation.block("ann", "ann", BlockPeriod.DAY));
        verify(sessionService, never()).endAll(any());
    }
}
