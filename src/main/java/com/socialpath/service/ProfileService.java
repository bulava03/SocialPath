package com.socialpath.service;

import com.socialpath.dto.request.UserUpdate;
import com.socialpath.entity.User;
import com.socialpath.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Saving a profile, shared by the website and the API. A new phone number is
 * not saved with the rest: a code goes to it, and the number replaces the
 * old one once the code is entered. A new email address is saved unconfirmed
 * and gets a confirmation link.
 */
@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserService userService;
    private final HandleAvatarService handleAvatarService;
    private final PhoneVerificationService phoneVerification;
    private final EmailVerificationService emailVerification;

    /**
     * What the user has to do after saving.
     * @param phoneCodeSent a code was sent to a new phone number
     * @param emailLinkSent the email address is new and has to be confirmed
     */
    public record Saved(boolean phoneCodeSent, boolean emailLinkSent) {
    }

    /**
     * Checks and saves the profile.
     * @param me the signed-in user, whose profile it is
     * @param form the submitted form
     * @param file a new avatar, or null
     * @param baseUrl where the app is reached, for the confirmation link
     * @return what has to be confirmed now
     * @throws IllegalArgumentException with a message for the form when it cannot be accepted
     * @throws com.socialpath.exception.InvalidImageException when the avatar is not a usable picture
     */
    public Saved save(User me, UserUpdate form, MultipartFile file, String baseUrl) throws IOException {
        // Whose profile it is comes from the session, never from the form.
        form.setLogin(me.getLogin());
        ValidationResult validation = userService.validateUserUpdate(form);
        if (!validation.isSuccess()) {
            throw new IllegalArgumentException(validation.getMessage());
        }
        UserUpdate update = handleAvatarService.updateAvatar(form, me, file);

        boolean newPhone = !update.getPhone().equals(me.getPhone());
        boolean newEmail = !update.getEmail().strip().equalsIgnoreCase(me.getEmail());
        userService.updateUser(update);

        if (newEmail) {
            emailVerification.sendLink(userService.findByLogin(me.getLogin()), baseUrl);
        }
        if (newPhone) {
            phoneVerification.requestCode(me, update.getPhone());
        }
        return new Saved(newPhone, newEmail);
    }
}
