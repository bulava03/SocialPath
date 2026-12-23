package com.socialpath.desktop.api;

/** The account is blocked: of all requests only those of {@link ModerationApi} are answered. */
public class AccountBlockedException extends ApiException {

    public AccountBlockedException(int status, String message) {
        super(status, message);
    }
}
