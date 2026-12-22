package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Confirmation;

/** The password is right, but the phone number has to be confirmed before signing in. */
public class ConfirmationRequiredException extends ApiException {

    private final transient Confirmation confirmation;

    public ConfirmationRequiredException(int status, String message, Confirmation confirmation) {
        super(status, message);
        this.confirmation = confirmation;
    }

    public Confirmation getConfirmation() {
        return confirmation;
    }
}
