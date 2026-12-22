package com.socialpath.desktop.api;

/**
 * An account as the API shows it.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id, or null
 */
public record UserSummary(String login, String firstName, String lastName, String imageId) {
}
