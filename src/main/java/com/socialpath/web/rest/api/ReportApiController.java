package com.socialpath.web.rest.api;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.ModerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reporting posts, comments and users to the site's administrators. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReportApiController {

    private final ModerationService moderation;

    @PostMapping("/posts/{postId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reportPost(@CurrentUser User me, @PathVariable Long postId, @RequestBody ReportForm form) {
        moderation.reportPublication(me.getLogin(), postId, form);
    }

    @PostMapping("/users/{login}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reportUser(@CurrentUser User me, @PathVariable String login, @RequestBody ReportForm form) {
        moderation.reportUser(me.getLogin(), login, form);
    }
}
