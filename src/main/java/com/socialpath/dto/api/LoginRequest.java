package com.socialpath.dto.api;

/**
 * Body of an API sign-in.
 * @param login a login, a confirmed phone number starting with +, or a confirmed email address
 * @param password the password
 */
public record LoginRequest(String login, String password) {

    /**
     * Keeps the password out of logs.
     * @return the request without its password
     */
    @Override
    public String toString() {
        return "LoginRequest[login=" + login + "]";
    }
}
