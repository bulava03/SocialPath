package com.socialpath.dto.api;

/**
 * A successful API sign-in.
 * @param token the session token, sent back as "Authorization: Bearer ..."
 * @param user who signed in
 */
public record LoginResponse(String token, UserSummary user) {

    /**
     * Keeps the token out of logs.
     * @return the response without its token
     */
    @Override
    public String toString() {
        return "LoginResponse[user=" + user + "]";
    }
}
