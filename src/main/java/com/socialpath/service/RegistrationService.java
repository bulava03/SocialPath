package com.socialpath.service;

import com.socialpath.dto.request.RegistrationForm;
import com.socialpath.entity.PhoneCode;
import com.socialpath.entity.User;
import com.socialpath.service.PhoneVerificationService.Outcome;
import com.socialpath.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * The steps of a registration, shared by the website and the API: the
 * account is created pending, and entering the code sent to its phone
 * number finishes it.
 */
@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final UserService userService;
    private final CountryService countryService;
    private final PhoneVerificationService phoneVerification;
    private final EmailVerificationService emailVerification;

    /**
     * Creates a pending account and sends a code to its number.
     * @param form the submitted form
     * @return the code now waiting to be entered
     * @throws IllegalArgumentException with a message for the form when it cannot be accepted
     */
    public PhoneCode register(RegistrationForm form) {
        if (userService.findByLogin(form.getLogin()) != null) {
            throw new IllegalArgumentException("This login is already taken.");
        }
        ValidationResult validation = userService.validateRegistration(form);
        if (!validation.isSuccess()) {
            throw new IllegalArgumentException(validation.getMessage());
        }
        User user = form.toUser();
        user.setCountry(countryService.resolve(form.getCountryCode()));
        user.setPendingSince(LocalDateTime.now());
        userService.addUser(user);
        return phoneVerification.requestCode(user);
    }

    /**
     * The code of an account whose number is not confirmed yet: a pending
     * registration, or an account from before numbers were confirmed (sent
     * here after its password was checked). A code for a new number of a
     * confirmed account (from the Security page) is not accepted here: this
     * step signs in without the password.
     * @param id the code id from the request
     * @return the code, if its registration is still pending
     */
    public Optional<PhoneCode> pendingCode(String id) {
        return phoneVerification.find(id).filter(code -> {
            User user = userService.findByLogin(code.getUserLogin());
            return user != null && (user.getPendingSince() != null || !user.isPhoneVerified());
        });
    }

    /**
     * Checks a typed code. The right one finishes the registration; a new
     * account then gets a link to confirm its email address too.
     * @param code the code that was sent
     * @param typed what the user entered
     * @param baseUrl where the app is reached, for the link
     * @return the outcome
     */
    public Outcome confirm(PhoneCode code, String typed, String baseUrl) {
        User user = userService.findByLogin(code.getUserLogin());
        boolean newAccount = user.getPendingSince() != null;
        Outcome outcome = phoneVerification.confirm(code, typed);
        if (outcome == Outcome.CONFIRMED && newAccount) {
            emailVerification.sendLink(user, baseUrl);
        }
        return outcome;
    }

    /**
     * Sends a new code, unless the last one went out too recently.
     * @param code the code last sent
     * @return true when a new one was sent
     */
    public boolean resend(PhoneCode code) {
        if (phoneVerification.secondsUntilResend(code) > 0) {
            return false;
        }
        phoneVerification.requestCode(userService.findByLogin(code.getUserLogin()));
        return true;
    }
}
