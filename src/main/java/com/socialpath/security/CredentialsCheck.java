package com.socialpath.security;

import com.socialpath.entity.User;
import com.socialpath.service.UserService;
import com.socialpath.validation.PhoneNumbers;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Checks what was typed to sign in, for the login form and the API alike.
 */
@Component
@RequiredArgsConstructor
public class CredentialsCheck {

    /** One message for every case, so it does not tell which logins or numbers have accounts. */
    public static final String REFUSED = "Incorrect login or password";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Finds the account and checks its password.
     * @param typed a login, a confirmed phone number starting with +, or a confirmed email address
     * @param password the password
     * @return the account, or empty when there is none or the password is wrong
     */
    public Optional<User> check(String typed, String password) {
        return Optional.ofNullable(findAccount(typed))
                .filter(user -> passwordEncoder.matches(password, user.getPassword()));
    }

    /**
     * Whether the account has to confirm its phone number before signing in:
     * a registration still waiting for its code, or an account from before
     * numbers were confirmed.
     * @param user the account
     * @return true when a code has to be entered first
     */
    public static boolean needsPhoneConfirmation(User user) {
        return user.getPendingSince() != null || !user.isPhoneVerified() && user.getPhone() != null;
    }

    /**
     * The account for what was typed in the login field. Something starting
     * with + is read as a phone number, something with @ as an email
     * address; either counts only once confirmed (an unconfirmed one may be
     * typed by several accounts). Anything else, or a number or address
     * nobody has confirmed, is looked up as a login.
     * @param typed the login field
     * @return the account, or null
     */
    private User findAccount(String typed) {
        String input = typed.strip();
        if (input.startsWith("+")) {
            User byPhone = PhoneNumbers.toE164(null, input).map(userService::findByVerifiedPhone).orElse(null);
            if (byPhone != null) {
                return byPhone;
            }
        } else if (input.contains("@")) {
            User byEmail = userService.findByVerifiedEmail(input);
            if (byEmail != null) {
                return byEmail;
            }
        }
        return userService.findByLogin(input);
    }
}
