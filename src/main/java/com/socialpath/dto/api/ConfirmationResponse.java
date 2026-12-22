package com.socialpath.dto.api;

/**
 * A phone code waiting to be entered before the user can sign in.
 * @param id names the confirmation in later requests
 * @param phone the number the code went to, as shown
 * @param resendIn seconds until another code can be sent
 * @param newAccount whether it is a registration, which can still be cancelled
 * @param demoInbox the path of the demo phone page with the code, or null when there is none
 */
public record ConfirmationResponse(String id, String phone, long resendIn, boolean newAccount, String demoInbox) {
}
