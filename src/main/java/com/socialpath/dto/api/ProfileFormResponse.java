package com.socialpath.dto.api;

import com.socialpath.dto.request.UserUpdate;
import com.socialpath.entity.ContactVisibility;
import com.socialpath.entity.User;

/**
 * The stored profile as the edit form shows it. The same names are sent back
 * to save it.
 * @param firstName the first name
 * @param lastName the last name
 * @param imageId the avatar's file id, or null
 * @param phoneRegion the country of the phone code
 * @param phoneNumber the number without its country code
 * @param phoneVisibility who sees the number
 * @param phoneConfirmed whether the number is confirmed; until then its visibility cannot be chosen
 * @param email the email address
 * @param emailVisibility who sees the address
 * @param emailConfirmed whether the address is confirmed; until then its visibility cannot be chosen
 * @param day the day of birth, or null
 * @param month the month of birth, 1 to 12, or null
 * @param year the year of birth, or null
 * @param countryCode the country's ISO code, or null
 * @param region the region
 * @param city the city
 * @param education the education
 * @param workplace the workplace
 */
public record ProfileFormResponse(String firstName, String lastName, String imageId, String phoneRegion,
                                  String phoneNumber, ContactVisibility phoneVisibility, boolean phoneConfirmed,
                                  String email, ContactVisibility emailVisibility, boolean emailConfirmed,
                                  String day, String month, String year, String countryCode, String region,
                                  String city, String education, String workplace) {

    /**
     * Fills the form from an account.
     * @param user the account
     * @return the form
     */
    public static ProfileFormResponse of(User user) {
        UserUpdate form = UserUpdate.from(user);
        return new ProfileFormResponse(form.getFirstName(), form.getLastName(), UserSummary.from(user).imageId(),
                form.getPhoneRegion(), form.getPhoneNumber(), form.getPhoneVisibility(), user.isPhoneVerified(),
                form.getEmail(), form.getEmailVisibility(), user.isEmailVerified(),
                form.getDay(), form.getMonth(), form.getYear(), form.getCountryCode(), form.getRegion(),
                form.getCity(), form.getEducation(), form.getWorkplace());
    }
}
