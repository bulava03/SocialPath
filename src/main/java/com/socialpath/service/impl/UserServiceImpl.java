package com.socialpath.service.impl;

import lombok.RequiredArgsConstructor;
import com.socialpath.entity.User;
import com.socialpath.entity.UserTheme;
import com.socialpath.dto.response.GroupSearchResult;
import com.socialpath.dto.response.UserSearchResult;
import com.socialpath.dto.request.DateOfBirthInput;
import com.socialpath.dto.request.RegistrationForm;
import com.socialpath.dto.request.UserUpdate;
import com.socialpath.repository.GroupRepository;
import com.socialpath.repository.UserRepository;
import com.socialpath.repository.UserThemeRepository;
import com.socialpath.validation.DateOfBirthResolver;
import com.socialpath.validation.ValidationResult;
import com.socialpath.validation.PhoneNumbers;
import com.socialpath.validation.PhoneInput;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.socialpath.service.CountryService;
import com.socialpath.service.UserService;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * User accounts and the social graph. Where the MongoDB edition issued
 * targeted $push/$pull updates on embedded arrays, this edition mutates the
 * mapped collections inside a transaction and lets JPA write the join tables
 * (friendships, friend_invites). Group membership is no longer mirrored on
 * the user: it is owned by group_members and queried through GroupRepository.
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final UserThemeRepository themeRepository;
    private final Validator validator;
    private final PasswordEncoder passwordEncoder;
    private final CountryService countryService;

    @Override
    public ValidationResult validateRegistration(RegistrationForm form) {
        return validateProfile(form, form.getEmail(), form.getCountryCode(), null);
    }

    @Override
    public ValidationResult validateUserUpdate(UserUpdate user) {
        return validateProfile(user, user.getEmail(), user.getCountryCode(), user.getLogin());
    }

    @Override
    public User findByVerifiedPhone(String phone) {
        return userRepository.findByVerifiedPhone(phone);
    }

    @Override
    public User findByVerifiedEmail(String email) {
        return userRepository.findByVerifiedEmail(email);
    }

    /**
     * Shared checks of the registration and profile forms: the date of birth
     * is assembled first, so the bean constraints (@Past) see the result, and
     * the phone number is checked and converted to E.164, and neither it nor
     * the email address may be one that another account has confirmed
     * (that number or address signs the other account in).
     * @param <F> a form with both a date of birth and a phone number
     * @param form the submitted form
     * @param email the email address from the form
     * @param countryCode the selected country code, possibly empty
     * @param login whose profile it is, or null for a new account
     * @return the first failure, or success
     */
    private <F extends DateOfBirthInput & PhoneInput> ValidationResult validateProfile(F form, String email,
                                                                                      String countryCode, String login) {
        ValidationResult dateOfBirth = DateOfBirthResolver.resolve(form);
        if (!dateOfBirth.isSuccess()) {
            return dateOfBirth;
        }
        ValidationResult phone = PhoneNumbers.resolve(form);
        if (!phone.isSuccess()) {
            return phone;
        }
        if (userRepository.isPhoneVerifiedByOther(form.getPhone(), login)) {
            return ValidationResult.failure(PHONE_TAKEN);
        }
        ValidationResult constraints = ValidationResult.of(validator.validate(form));
        if (!constraints.isSuccess()) {
            return constraints;
        }
        if (userRepository.isEmailVerifiedByOther(email.strip(), login)) {
            return ValidationResult.failure(EMAIL_TAKEN);
        }
        if (!countryService.isValidCode(countryCode)) {
            return ValidationResult.failure("Unknown country.");
        }
        return ValidationResult.success();
    }

    @Override
    public User findByLogin(String login) {
        return userRepository.findByLogin(login);
    }

    @Override
    public List<User> findAll() {
        return userRepository.findAll();
    }

    @Override
    @Transactional
    public void addUser(User user) {
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        userRepository.save(user);
        themeRepository.save(new UserTheme(user.getLogin()));
    }

    @Override
    @Transactional
    public void updateUser(UserUpdate userUpdate) {
        User user = userRepository.findByLogin(userUpdate.getLogin());
        if (user == null) {
            return;
        }
        user.setFirstName(userUpdate.getFirstName());
        user.setLastName(userUpdate.getLastName());
        String email = userUpdate.getEmail().strip();
        if (!email.equalsIgnoreCase(user.getEmail())) {
            // A new address is the owner's only until its link is opened.
            user.setEmailVerified(false);
        }
        user.setEmail(email);
        // The phone number is not set here: a new one replaces the old only
        // once its code is entered (PhoneVerificationService).
        // Who sees a contact can be chosen once it is confirmed; the form
        // leaves the choice out until then.
        if (userUpdate.getPhoneVisibility() != null && user.isPhoneVerified()) {
            user.setPhoneVisibility(userUpdate.getPhoneVisibility());
        }
        if (userUpdate.getEmailVisibility() != null && user.isEmailVerified()) {
            user.setEmailVisibility(userUpdate.getEmailVisibility());
        }
        user.setDateOfBirth(userUpdate.getDateOfBirth());
        user.setCountry(countryService.resolve(userUpdate.getCountryCode()));
        user.setRegion(userUpdate.getRegion());
        user.setCity(userUpdate.getCity());
        user.setEducation(userUpdate.getEducation());
        user.setWorkplace(userUpdate.getWorkplace());
        user.setImageId(userUpdate.getImageId());
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void updatePassword(String login, String rawPassword) {
        User user = userRepository.findByLogin(login);
        if (user == null) {
            return;
        }
        user.setPassword(passwordEncoder.encode(rawPassword));
        userRepository.save(user);
    }

    @Override
    public List<UserSearchResult> findUsersFriends(String login) {
        User user = userRepository.findByLogin(login);
        return user == null ? List.of() : toSearchResults(user.getFriends(), login);
    }

    @Override
    public List<GroupSearchResult> findUsersGroups(String login) {
        return groupRepository.findByMembersContains(login).stream()
                .map(GroupSearchResult::from)
                .toList();
    }

    @Override
    public List<UserSearchResult> findUsersFriendsInvitations(String login) {
        User user = userRepository.findByLogin(login);
        return user == null ? List.of() : toSearchResults(user.getFriendInvites(), login);
    }

    /**
     * Loads the given users for a list view, leaving out the viewer.
     * @param logins logins to load
     * @param viewerLogin the current user's login
     * @return the users as list items
     */
    private List<UserSearchResult> toSearchResults(List<String> logins, String viewerLogin) {
        return userRepository.findByLoginIn(logins).stream()
                .filter(user -> !user.getLogin().equals(viewerLogin))
                .map(UserSearchResult::from)
                .toList();
    }

    @Override
    @Transactional
    public void acceptToFriends(String myId, String anotherId) {
        requireAnotherUser(myId, anotherId);
        addFriendOneWay(myId, anotherId);
        addFriendOneWay(anotherId, myId);
    }

    @Override
    @Transactional
    public void inviteUser(String myId, String anotherId) {
        requireAnotherUser(myId, anotherId);
        User invited = userRepository.findByLogin(anotherId);
        if (invited == null) {
            return;
        }
        if (!invited.getFriendInvites().contains(myId)) {
            invited.getFriendInvites().add(myId);
            userRepository.save(invited);
        }
    }

    @Override
    @Transactional
    public void removeFromInvitations(String myId, String anotherId) {
        User user = userRepository.findByLogin(myId);
        if (user == null) {
            return;
        }
        user.getFriendInvites().remove(anotherId);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void removeFromFriends(String myId, String anotherId) {
        removeFriendOneWay(myId, anotherId);
        removeFriendOneWay(anotherId, myId);
    }

    /**
     * The UI never offers it, but a forged request could otherwise make a user
     * their own friend. The database refuses such rows too (V5 migration).
     * @param myId the acting user
     * @param anotherId the user the action is aimed at
     */
    private static void requireAnotherUser(String myId, String anotherId) {
        if (myId.equals(anotherId)) {
            throw new IllegalArgumentException(SELF_FRIENDSHIP);
        }
    }

    private void addFriendOneWay(String owner, String friend) {
        User user = userRepository.findByLogin(owner);
        if (user == null) {
            return;
        }
        if (!user.getFriends().contains(friend)) {
            user.getFriends().add(friend);
            userRepository.save(user);
        }
    }

    private void removeFriendOneWay(String owner, String friend) {
        User user = userRepository.findByLogin(owner);
        if (user == null) {
            return;
        }
        user.getFriends().remove(friend);
        userRepository.save(user);
    }
}
