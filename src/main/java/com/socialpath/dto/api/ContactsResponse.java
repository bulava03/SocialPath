package com.socialpath.dto.api;

/**
 * What is confirmed of the user's phone number and email address.
 * @param phone the number as shown, or null when there is none
 * @param phoneConfirmed whether it is confirmed
 * @param pendingPhone a number waiting for its code, or null
 * @param phoneResendIn seconds until another code can be sent
 * @param demoInbox the path of the demo phone page with the code, or null
 * @param email the email address
 * @param emailConfirmed whether it is confirmed
 * @param emailResendIn seconds until another link can be sent
 * @param mailInbox the address of the test mail inbox, or null
 */
public record ContactsResponse(String phone, boolean phoneConfirmed, String pendingPhone, long phoneResendIn,
                               String demoInbox, String email, boolean emailConfirmed, long emailResendIn,
                               String mailInbox) {
}
