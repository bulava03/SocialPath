package com.socialpath.dto.api;

/**
 * The password was right, but the phone number has to be confirmed first.
 * @param error what to tell the user
 * @param confirmation the code that was sent
 */
public record ConfirmationRequired(String error, ConfirmationResponse confirmation) {
}
