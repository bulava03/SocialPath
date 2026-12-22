package com.socialpath.dto.api;

import com.socialpath.dto.response.FriendshipStatus;
import com.socialpath.entity.ContactVisibility;
import com.socialpath.entity.User;

import java.time.LocalDate;

/**
 * A user's page, with only what the viewer may see.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id, or null
 * @param phone the phone number, or null when hidden from the viewer
 * @param email the email address, or null when hidden from the viewer
 * @param dateOfBirth the date of birth, or null
 * @param country the country's name, or null
 * @param region the region, may be null
 * @param city the city, may be null
 * @param education the education, may be null
 * @param workplace the workplace, may be null
 * @param friendship the viewer's relation to the user; null on one's own page
 */
public record ProfileResponse(String login, String firstName, String lastName, String imageId,
                              Contact phone, Contact email, LocalDate dateOfBirth, String country,
                              String region, String city, String education, String workplace,
                              FriendshipStatus friendship) {

    /**
     * A phone number or email address.
     * @param value the contact as shown
     * @param visibility who else sees it; told to the owner only, null for others
     * @param confirmed whether the owner has confirmed it
     */
    public record Contact(String value, ContactVisibility visibility, boolean confirmed) {
    }

    /**
     * Builds the page of a user for a viewer.
     * @param user the page owner
     * @param viewer the signed-in user
     * @return the page
     */
    public static ProfileResponse of(User user, User viewer) {
        boolean own = user.getLogin().equals(viewer.getLogin());
        UserSummary summary = UserSummary.from(user);
        return new ProfileResponse(summary.login(), summary.firstName(), summary.lastName(), summary.imageId(),
                phoneOf(user, viewer, own), emailOf(user, viewer, own),
                user.getDateOfBirth() == null ? null : user.getDateOfBirth().toLocalDate(),
                user.getCountry() == null ? null : user.getCountry().getName(),
                user.getRegion(), user.getCity(), user.getEducation(), user.getWorkplace(),
                own ? null : FriendshipStatus.between(viewer, user));
    }

    private static Contact phoneOf(User user, User viewer, boolean own) {
        if (!user.phoneVisibleTo(viewer.getLogin()) || user.getPhoneForDisplay() == null) {
            return null;
        }
        return new Contact(user.getPhoneForDisplay(), own ? user.getPhoneVisibility() : null, user.isPhoneVerified());
    }

    private static Contact emailOf(User user, User viewer, boolean own) {
        if (!user.emailVisibleTo(viewer.getLogin())) {
            return null;
        }
        return new Contact(user.getEmail(), own ? user.getEmailVisibility() : null, user.isEmailVerified());
    }
}
