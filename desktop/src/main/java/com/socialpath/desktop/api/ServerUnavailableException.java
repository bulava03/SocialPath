package com.socialpath.desktop.api;

/** No usable answer: the server is off, unreachable, or is not SocialPath. */
public class ServerUnavailableException extends RuntimeException {

    public ServerUnavailableException(String message) {
        super(message);
    }

    public ServerUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
