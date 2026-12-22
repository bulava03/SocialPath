package com.socialpath.desktop.model;

import java.time.LocalDate;

/**
 * A user's page.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id, or null
 * @param phone the phone number, or null when it is hidden
 * @param email the email address, or null when it is hidden
 * @param dateOfBirth the date of birth, or null
 * @param country the country, or null
 * @param region the region, may be null
 * @param city the city, may be null
 * @param education the education, may be null
 * @param workplace the workplace, may be null
 * @param friendship the relation to the signed-in user, null on one's own page
 */
public record Profile(String login, String firstName, String lastName, String imageId, Contact phone, Contact email,
                      LocalDate dateOfBirth, String country, String region, String city, String education,
                      String workplace, Friendship friendship) {

    /**
     * A phone number or email address.
     * @param value the contact
     * @param visibility who else sees it, null on others' pages
     * @param confirmed whether the owner has confirmed it
     */
    public record Contact(String value, ContactVisibility visibility, boolean confirmed) {
    }

    public String fullName() {
        return Names.full(firstName, lastName);
    }
}
