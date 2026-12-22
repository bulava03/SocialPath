package com.socialpath.desktop.model;

/**
 * A code sent to a phone number, to be entered before signing in.
 * @param id names it in requests
 * @param phone the number
 * @param resendIn seconds until another code can be sent
 * @param newAccount whether it finishes a registration
 * @param demoInbox the path of the page with demo messages, or null
 */
public record Confirmation(String id, String phone, long resendIn, boolean newAccount, String demoInbox) {
}
