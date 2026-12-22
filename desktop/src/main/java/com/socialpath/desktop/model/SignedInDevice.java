package com.socialpath.desktop.model;

import java.time.Instant;

/**
 * A session of the account.
 * @param id its id
 * @param browser the browser or program
 * @param os the operating system
 * @param ip the address of the last request
 * @param location where that is, or null
 * @param createdAt when the user signed in
 * @param lastSeenAt when it was last used
 * @param current whether it is this program's own
 */
public record SignedInDevice(String id, String browser, String os, String ip, String location, Instant createdAt,
                             Instant lastSeenAt, boolean current) {
}
