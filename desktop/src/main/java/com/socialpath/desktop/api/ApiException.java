package com.socialpath.desktop.api;

/** The server answered a request with an error. */
public class ApiException extends RuntimeException {

    private final int status;

    /**
     * An error answer.
     * @param status the HTTP status
     * @param message what went wrong, fit to show to the user
     */
    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
