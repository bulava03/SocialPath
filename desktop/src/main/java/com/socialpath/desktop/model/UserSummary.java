package com.socialpath.desktop.model;

/**
 * An account in short.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id, or null
 */
public record UserSummary(String login, String firstName, String lastName, String imageId) {

    public String fullName() {
        return Names.full(firstName, lastName);
    }
}
