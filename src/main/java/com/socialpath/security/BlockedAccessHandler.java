package com.socialpath.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * What a signed-in user with a blocked account gets instead of the site:
 * pages lead to the screen about the block, and anything else is refused with
 * a mark by which a program knows why.
 */
@Component
public class BlockedAccessHandler implements AccessDeniedHandler {

    private final AccessDeniedHandler usual = new AccessDeniedHandlerImpl();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException denied)
            throws IOException, ServletException {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        if (who == null || !(who.getPrincipal() instanceof SecurityUser viewer) || !viewer.getUser().isBlocked()) {
            usual.handle(request, response, denied);
        } else if (HttpMethod.GET.matches(request.getMethod()) && !JwtAuthenticationEntryPoint.isRest(request)) {
            response.sendRedirect("/decisions");
        } else {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Your account is blocked.\",\"blocked\":true}");
        }
    }
}
