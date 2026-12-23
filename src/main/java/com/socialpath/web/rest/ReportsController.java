package com.socialpath.web.rest;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.dto.response.OperationResult;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.ModerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The "Report" buttons of the site's pages. */
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportsController {

    private final ModerationService moderation;

    @PostMapping("/post/{id}")
    public OperationResult reportPost(@CurrentUser User me, @PathVariable Long id, ReportForm form) {
        moderation.reportPublication(me.getLogin(), id, form);
        return OperationResult.of("OK");
    }

    @PostMapping("/user/{login}")
    public OperationResult reportUser(@CurrentUser User me, @PathVariable String login, ReportForm form) {
        moderation.reportUser(me.getLogin(), login, form);
        return OperationResult.of("OK");
    }
}
