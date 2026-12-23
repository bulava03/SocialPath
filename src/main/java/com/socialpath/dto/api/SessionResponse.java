package com.socialpath.dto.api;

import com.socialpath.dto.response.SessionView;

import java.time.Instant;

/**
 * A signed-in device.
 * @param id the session id
 * @param browser the browser or program
 * @param os the operating system
 * @param ip the address of the last request
 * @param location where that address is, or null
 * @param createdAt when the user signed in
 * @param lastSeenAt the last request, roughly
 * @param current whether this very request was made with it
 */
public record SessionResponse(String id, String browser, String os, String ip, String location,
                              Instant createdAt, Instant lastSeenAt, boolean current) {

    /**
     * Converts a session of the Settings page.
     * @param session the session
     * @return the API form
     */
    public static SessionResponse from(SessionView session) {
        return new SessionResponse(session.id(), session.browser(), session.os(), session.ip(), session.location(),
                ApiTime.toInstant(session.createdAt()), ApiTime.toInstant(session.lastSeenAt()), session.current());
    }
}
