package com.socialpath.desktop.model;

/**
 * The state of the signed-in user's phone number and email address.
 * @param phone the number, or null
 * @param phoneConfirmed whether it is confirmed
 * @param pendingPhone a number waiting for its code, or null
 * @param phoneResendIn seconds until another code can be sent
 * @param demoInbox the path of the page with demo messages, or null
 * @param email the address
 * @param emailConfirmed whether it is confirmed
 * @param emailResendIn seconds until another link can be sent
 * @param mailInbox the address of the test mail inbox, or null
 */
public record Contacts(String phone, boolean phoneConfirmed, String pendingPhone, long phoneResendIn,
                       String demoInbox, String email, boolean emailConfirmed, long emailResendIn,
                       String mailInbox) {
}
