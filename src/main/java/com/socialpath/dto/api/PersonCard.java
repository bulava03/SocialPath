package com.socialpath.dto.api;

import com.socialpath.dto.response.UserSearchResult;

/**
 * A person in a list: search results, friends, requests, group members. The
 * email address is left out: who may see it is decided on the person's page.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id, or null
 * @param workplace the workplace, may be null
 * @param education the education, may be null
 * @param city the city, may be null
 * @param region the region, may be null
 * @param country the country's name, or null
 */
public record PersonCard(String login, String firstName, String lastName, String imageId, String workplace,
                         String education, String city, String region, String country) {

    /**
     * Converts a list item of the pages.
     * @param user the list item
     * @return the API form
     */
    public static PersonCard from(UserSearchResult user) {
        String imageId = user.getImageId();
        return new PersonCard(user.getAnotherUserLogin(), user.getFirstName(), user.getLastName(),
                imageId == null || imageId.isEmpty() ? null : imageId, user.getWorkplace(), user.getEducation(),
                user.getCity(), user.getRegion(), user.getCountryName());
    }
}
