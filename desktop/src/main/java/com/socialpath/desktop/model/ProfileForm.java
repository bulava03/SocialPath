package com.socialpath.desktop.model;

/**
 * The signed-in user's stored profile, for editing.
 * @param firstName the first name
 * @param lastName the last name
 * @param imageId the avatar's file id, or null
 * @param phoneRegion the country of the phone code
 * @param phoneNumber the number without the code
 * @param phoneVisibility who sees the number
 * @param phoneConfirmed whether it is confirmed
 * @param email the email address
 * @param emailVisibility who sees the address
 * @param emailConfirmed whether it is confirmed
 * @param day the day of birth
 * @param month the month of birth, 1 to 12
 * @param year the year of birth
 * @param countryCode the country's ISO code
 * @param region the region
 * @param city the city
 * @param education the education
 * @param workplace the workplace
 */
public record ProfileForm(String firstName, String lastName, String imageId, String phoneRegion, String phoneNumber,
                          ContactVisibility phoneVisibility, boolean phoneConfirmed, String email,
                          ContactVisibility emailVisibility, boolean emailConfirmed, String day, String month,
                          String year, String countryCode, String region, String city, String education,
                          String workplace) {

    /**
     * What has to be confirmed after saving.
     * @param phoneCodeSent a code went to a new number
     * @param emailLinkSent the address is new
     */
    public record Saved(boolean phoneCodeSent, boolean emailLinkSent) {
    }
}
