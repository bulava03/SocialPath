package com.socialpath;

import com.socialpath.dto.response.NotificationView;
import com.socialpath.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What the bell shows, and when it stops ringing. */
@Import(NotificationService.class)
class NotificationServiceTest extends MySqlRepositoryTest {

    @Autowired
    private NotificationService notifications;

    @BeforeEach
    void people() {
        user("alex");
        user("bob");
    }

    private long tell(String user, String kind, String decision, String report) {
        jdbc.update("INSERT INTO notifications (user_login, kind, decision_id, report_id, created_at) VALUES (?, ?, "
                + decision + ", " + report + ", NOW(6))", user, kind);
        return jdbc.queryForObject("SELECT MAX(id) FROM notifications", Long.class);
    }

    @Test
    void notifications_TellWhatTheyAreAbout_AndWhereToLook() {
        jdbc.update("INSERT INTO decisions (kind, user_login, reason, post_text, made_at) "
                + "VALUES ('DELETE_POST', 'alex', 'SPAM', 'My watches', NOW(6))");
        long decision = jdbc.queryForObject("SELECT MAX(id) FROM decisions", Long.class);
        jdbc.update("INSERT INTO reports (kind, user_login, reporter_login, reason, created_at, outcome) "
                + "VALUES ('USER', 'bob', 'alex', 'SPAM', NOW(6), 'DISMISSED')");
        long report = jdbc.queryForObject("SELECT MAX(id) FROM reports", Long.class);
        tell("alex", "POST_DELETED", String.valueOf(decision), "NULL");
        tell("alex", "REPORT_CLOSED", "NULL", String.valueOf(report));
        tell("alex", "UNBLOCKED", "NULL", "NULL");
        tell("bob", "BLOCKED", "NULL", "NULL");

        List<NotificationView> shown = notifications.of("alex");
        assertEquals(3, shown.size());
        assertNull(shown.get(0).getLink());
        assertEquals("No violation was found", shown.get(1).detail());
        assertEquals("/reports#report-" + report, shown.get(1).getLink());
        assertEquals("My watches", shown.get(2).detail());
        assertEquals(List.of(false, false, true), shown.stream().map(NotificationView::appealable).toList());
        jdbc.update("INSERT INTO appeals (decision_id, instance, text, created_at) VALUES (?, 2, 'No', NOW(6))", decision);
        assertFalse(notifications.of("alex").get(2).appealable(), "it is being considered");
        assertEquals("/decisions#decision-" + decision, shown.get(2).getLink());
    }

    @Test
    void whatWasShown_IsRead_AndWhatCameLaterIsNot() {
        tell("alex", "BLOCKED", "NULL", "NULL");
        long shown = tell("alex", "UNBLOCKED", "NULL", "NULL");
        tell("alex", "BLOCKED", "NULL", "NULL");
        long bobs = tell("bob", "BLOCKED", "NULL", "NULL");
        assertEquals(3, notifications.unread("alex"));

        notifications.markRead("alex", shown);
        assertEquals(1, notifications.unread("alex"));
        notifications.markRead("alex", bobs);
        assertEquals(0, notifications.unread("alex"));
        assertEquals(1, notifications.unread("bob"));
    }
}
