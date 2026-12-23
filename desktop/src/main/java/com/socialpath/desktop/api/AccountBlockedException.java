package com.socialpath.desktop.api;

/** The password is right, but the account is blocked. */
public class AccountBlockedException extends ApiException {

    private final String appealPass;

    /**
     * An answer to signing in.
     * @param status the HTTP status
     * @param message until when the account is blocked
     * @param appealPass opens the decisions about the user, see {@link ApiClient#withPass}
     */
    public AccountBlockedException(int status, String message, String appealPass) {
        super(status, message);
        this.appealPass = appealPass;
    }

    public String getAppealPass() {
        return appealPass;
    }
}
