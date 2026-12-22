package com.socialpath.web.rest.api;

import com.socialpath.dto.api.LoginResponse;
import com.socialpath.dto.api.UserSummary;
import com.socialpath.entity.User;
import com.socialpath.entity.UserSession;
import com.socialpath.exception.UserBannedException;
import com.socialpath.security.JwtTokenProvider;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/** The last step of every way in through the API: opens a session and hands out its token. */
@Component
@RequiredArgsConstructor
class ApiSignIn {

    private final SessionService sessionService;
    private final JwtTokenProvider jwtTokenProvider;

    ResponseEntity<Object> complete(User user, HttpServletRequest request) {
        if (!SecurityUser.fromUser(user).isEnabled()) {
            throw new UserBannedException("Account is banned");
        }
        UserSession session = sessionService.open(user.getLogin(), request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new LoginResponse(jwtTokenProvider.createToken(session), UserSummary.from(user)));
    }
}
