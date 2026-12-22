package com.socialpath.dto.api;

/**
 * A code typed from an SMS.
 * @param code what the user entered
 */
public record CodeRequest(String code) {
}
