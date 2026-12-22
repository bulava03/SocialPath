package com.socialpath.web.rest.api;

import com.socialpath.dto.api.CodeRequest;
import com.socialpath.dto.api.ContactsResponse;
import com.socialpath.dto.api.ProfileFormResponse;
import com.socialpath.dto.api.SessionResponse;
import com.socialpath.dto.request.ChangePasswordForm;
import com.socialpath.dto.request.UserUpdate;
import com.socialpath.config.MailInbox;
import com.socialpath.entity.EmailLink;
import com.socialpath.entity.PhoneCode;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentSession;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.EmailVerificationService;
import com.socialpath.service.PhoneVerificationService;
import com.socialpath.service.PhoneVerificationService.Outcome;
import com.socialpath.service.ProfileService;
import com.socialpath.service.SessionService;
import com.socialpath.service.UserService;
import com.socialpath.validation.PhoneNumbers;
import com.socialpath.validation.ValidationResult;
import com.socialpath.web.PhoneCodeMessages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** The signed-in user's own account: profile, password, contacts and sessions. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class AccountApiController {

    private final UserService userService;
    private final ProfileService profileService;
    private final SessionService sessionService;
    private final PhoneVerificationService phoneVerification;
    private final EmailVerificationService emailVerification;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final Confirmations confirmations;
    private final MailInbox mailInbox;

    @GetMapping("/profile")
    public ProfileFormResponse profile(@CurrentUser User me) {
        return ProfileFormResponse.of(me);
    }

    /**
     * Saves the profile, sent as multipart/form-data because of the avatar.
     * @param me the signed-in user
     * @param form the profile
     * @param file a new avatar, if one was chosen
     * @param request the request, for the address in the confirmation link
     * @return what has to be confirmed now
     */
    @PostMapping("/profile")
    public ProfileService.Saved saveProfile(@CurrentUser User me, UserUpdate form,
                                            @RequestParam(required = false) MultipartFile file,
                                            HttpServletRequest request) throws IOException {
        return profileService.save(me, form, file, baseUrl(request));
    }

    /**
     * Changes the password and ends every other session.
     * @param me the signed-in user
     * @param sessionId the session of the request, which stays
     * @param form the old password and the new one, typed twice
     */
    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@CurrentUser User me, @RequestAttribute(CurrentSession.ATTRIBUTE) String sessionId,
                               @RequestBody ChangePasswordForm form) {
        ValidationResult validation = ValidationResult.of(validator.validate(form));
        if (!validation.isSuccess()) {
            throw new IllegalArgumentException(validation.getMessage());
        }
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new IllegalArgumentException("The new passwords do not match.");
        }
        if (!passwordEncoder.matches(form.getOldPassword(), me.getPassword())) {
            throw new IllegalArgumentException("The old password is incorrect.");
        }
        userService.updatePassword(me.getLogin(), form.getPassword());
        sessionService.endOthers(me.getLogin(), sessionId);
    }

    @GetMapping("/sessions")
    public List<SessionResponse> sessions(@CurrentUser User me,
                                          @RequestAttribute(CurrentSession.ATTRIBUTE) String sessionId) {
        return sessionService.list(me.getLogin(), sessionId).stream().map(SessionResponse::from).toList();
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endSession(@CurrentUser User me, @PathVariable String id) {
        sessionService.end(me.getLogin(), id);
    }

    /**
     * Ends every session but the one the request is made with.
     * @param me the signed-in user
     * @param sessionId the session that stays
     */
    @DeleteMapping("/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endOtherSessions(@CurrentUser User me,
                                 @RequestAttribute(CurrentSession.ATTRIBUTE) String sessionId) {
        sessionService.endOthers(me.getLogin(), sessionId);
    }

    @GetMapping("/contacts")
    public ContactsResponse contacts(@CurrentUser User me) {
        Optional<PhoneCode> code = waitingCode(me);
        Optional<EmailLink> link = emailVerification.findFor(me.getLogin());
        return new ContactsResponse(me.getPhoneForDisplay(), me.isPhoneVerified(),
                code.map(sent -> PhoneNumbers.formatInternational(sent.getPhone())).orElse(null),
                code.map(phoneVerification::secondsUntilResend).orElse(0L),
                code.map(confirmations::demoInbox).orElse(null),
                me.getEmail(), me.isEmailVerified(),
                link.map(emailVerification::secondsUntilResend).orElse(0L), mailInbox.getUrl());
    }

    /**
     * Sends the code again: to the number waiting for confirmation, or to
     * the profile's number while it is unconfirmed.
     * @param me the signed-in user
     */
    @PostMapping("/phone/code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendPhoneCode(@CurrentUser User me) {
        Optional<PhoneCode> waiting = waitingCode(me);
        String target = waiting.map(PhoneCode::getPhone).orElse(me.isPhoneVerified() ? null : me.getPhone());
        if (target == null) {
            throw new IllegalArgumentException(me.isPhoneVerified() ? "Your number is already confirmed."
                    : "Enter the number in your profile first.");
        }
        long wait = waiting.map(phoneVerification::secondsUntilResend).orElse(0L);
        if (wait > 0) {
            throw new IllegalArgumentException("You can ask for a new code in " + wait + " s.");
        }
        phoneVerification.requestCode(me, target);
    }

    @PostMapping("/phone/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPhone(@CurrentUser User me, @RequestBody CodeRequest body) {
        PhoneCode code = waitingCode(me).orElseThrow(
                () -> new IllegalArgumentException("This code can no longer be used. Send a new one."));
        Outcome outcome = phoneVerification.confirm(code, body.code());
        if (outcome != Outcome.CONFIRMED) {
            throw new IllegalArgumentException(PhoneCodeMessages.of(outcome, code));
        }
    }

    @PostMapping("/email/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendEmailLink(@CurrentUser User me, HttpServletRequest request) {
        if (me.isEmailVerified()) {
            throw new IllegalArgumentException("Your address is already confirmed.");
        }
        long wait = emailVerification.findFor(me.getLogin()).map(emailVerification::secondsUntilResend).orElse(0L);
        if (wait > 0) {
            throw new IllegalArgumentException("You can ask for a new link in " + wait + " s.");
        }
        if (!emailVerification.sendLink(me, baseUrl(request))) {
            throw new IllegalArgumentException("The letter could not be sent. Try again later.");
        }
    }

    private Optional<PhoneCode> waitingCode(User me) {
        return phoneVerification.findWaiting(me.getLogin()).filter(me::needsCode);
    }

    private static String baseUrl(HttpServletRequest request) {
        return ServletUriComponentsBuilder.fromContextPath(request).toUriString();
    }
}
