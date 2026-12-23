package com.socialpath.web.rest.api;

import com.socialpath.dto.api.DecisionResponse;
import com.socialpath.dto.api.SentReportResponse;
import com.socialpath.dto.response.ApiError;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.security.JwtTokenProvider;
import com.socialpath.service.DecisionService;
import com.socialpath.service.ReportService;
import com.socialpath.web.DecisionReader;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Function;

/**
 * The reports a user has sent, and the administrators' decisions about them
 * with appeals. The decisions are also open to a user with a blocked
 * account, who gets a pass for them when signing in.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ModerationApiController {

    private final ReportService reports;
    private final DecisionService decisions;
    private final DecisionReader reader;
    private final JwtTokenProvider tokens;

    /**
     * What there is to look at.
     * @param reports whether the user has sent any reports
     * @param decisions whether there are any decisions about them
     */
    public record Overview(boolean reports, boolean decisions) {
    }

    /**
     * An appeal.
     * @param text why the decision is wrong
     */
    public record Appeal(String text) {
    }

    @GetMapping("/me/moderation")
    public Overview overview(@CurrentUser User me) {
        return new Overview(reports.anyOf(me.getLogin()), decisions.anyAbout(me.getLogin()));
    }

    @GetMapping("/me/reports")
    public List<SentReportResponse> reports(@CurrentUser User me) {
        return reports.of(me.getLogin()).stream().map(SentReportResponse::from).toList();
    }

    @GetMapping("/decisions")
    public ResponseEntity<Object> decisions(HttpServletRequest request) {
        return with(request, user -> ResponseEntity.ok(
                decisions.about(user.getLogin()).stream().map(DecisionResponse::from).toList()));
    }

    @PostMapping("/decisions/{id}/appeal")
    public ResponseEntity<Object> appeal(HttpServletRequest request, @PathVariable long id, @RequestBody Appeal appeal) {
        return with(request, user -> {
            decisions.appeal(user.getLogin(), id, appeal.text());
            return ResponseEntity.noContent().build();
        });
    }

    private ResponseEntity<Object> with(HttpServletRequest request, Function<User, ResponseEntity<Object>> action) {
        String pass = tokens.hasBearerToken(request) ? tokens.resolveToken(request) : null;
        return reader.find(pass).map(action).orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError("Sign in again.")));
    }
}
