package com.socialpath.web.rest.api;

import com.socialpath.dto.api.DecisionResponse;
import com.socialpath.dto.api.NotificationResponse;
import com.socialpath.dto.api.SentReportResponse;
import com.socialpath.dto.response.BlockView;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.DecisionService;
import com.socialpath.service.NotificationService;
import com.socialpath.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The reports a user has sent, the administrators' decisions about them with
 * appeals, and the notifications. Together with signing out this is all that
 * is open to a user with a blocked account.
 */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class ModerationApiController {

    private final ReportService reports;
    private final DecisionService decisions;
    private final NotificationService notifications;

    /**
     * What there is to look at.
     * @param block the block of the account, or null; once it has the last word, there is nothing else to show
     * @param reports whether the user has sent any reports
     * @param decisions whether there are any decisions about them
     * @param unread how many notifications they have not read
     */
    public record Overview(BlockView block, boolean reports, boolean decisions, int unread) {
    }

    /**
     * An appeal.
     * @param text why the decision is wrong
     */
    public record Appeal(String text) {
    }

    /**
     * What has been shown to the user.
     * @param latest the newest notification shown
     */
    public record Read(long latest) {
    }

    @GetMapping("/moderation")
    public Overview overview(@CurrentUser User me) {
        return new Overview(decisions.blockOf(me), reports.anyOf(me.getLogin()), decisions.anyAbout(me.getLogin()),
                notifications.unread(me.getLogin()));
    }

    @GetMapping("/reports")
    public List<SentReportResponse> reports(@CurrentUser User me) {
        return reports.of(me.getLogin()).stream().map(SentReportResponse::from).toList();
    }

    @GetMapping("/decisions")
    public List<DecisionResponse> decisions(@CurrentUser User me) {
        return decisions.about(me.getLogin()).stream().map(DecisionResponse::from).toList();
    }

    @PostMapping("/decisions/{id}/appeal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void appeal(@CurrentUser User me, @PathVariable long id, @RequestBody Appeal appeal) {
        decisions.appeal(me, id, appeal.text());
    }

    @GetMapping("/notifications")
    public List<NotificationResponse> notifications(@CurrentUser User me) {
        return notifications.of(me.getLogin()).stream().map(NotificationResponse::from).toList();
    }

    @PostMapping("/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@CurrentUser User me, @RequestBody Read read) {
        notifications.markRead(me.getLogin(), read.latest());
    }
}
