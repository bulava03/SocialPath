package com.socialpath.dto.api;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Times are stored in the server's local time; the API gives them in UTC, as a client may be in another zone. */
final class ApiTime {

    private ApiTime() {
    }

    static Instant toInstant(LocalDateTime stored) {
        return stored == null ? null : stored.atZone(ZoneId.systemDefault()).toInstant();
    }
}
