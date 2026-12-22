package com.socialpath.dto.api;

import com.socialpath.entity.User;

/**
 * What the API shows of an account: never its contacts or password hash.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id for /images/{id}, or null
 */
public record UserSummary(String login, String firstName, String lastName, String imageId) {

    /**
     * Picks the public fields of an account.
     * @param user the account
     * @return its summary
     */
    public static UserSummary from(User user) {
        String imageId = user.getImageId();
        return new UserSummary(user.getLogin(), user.getFirstName(), user.getLastName(),
                imageId == null || imageId.isEmpty() ? null : imageId);
    }
}
