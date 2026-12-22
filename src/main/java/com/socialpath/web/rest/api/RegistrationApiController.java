package com.socialpath.web.rest.api;

import com.socialpath.dto.api.CodeRequest;
import com.socialpath.dto.api.ConfirmationResponse;
import com.socialpath.dto.api.ReferenceResponse;
import com.socialpath.dto.api.ReferenceResponse.Option;
import com.socialpath.dto.request.RegistrationForm;
import com.socialpath.entity.ContactVisibility;
import com.socialpath.entity.Country;
import com.socialpath.entity.GroupCategory;
import com.socialpath.entity.PhoneCode;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.service.CountryService;
import com.socialpath.service.PhoneVerificationService;
import com.socialpath.service.PhoneVerificationService.Outcome;
import com.socialpath.service.RegistrationService;
import com.socialpath.service.UserService;
import com.socialpath.validation.PhoneNumbers;
import com.socialpath.web.PhoneCodeMessages;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Arrays;
import java.util.List;

/** Signing up, and the lists its form needs; open to everyone. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RegistrationApiController {

    private final RegistrationService registration;
    private final PhoneVerificationService phoneVerification;
    private final UserService userService;
    private final CountryService countryService;
    private final Confirmations confirmations;
    private final ApiSignIn signIn;

    @GetMapping("/reference")
    public ReferenceResponse reference() {
        List<Country> countries = countryService.findAll();
        return new ReferenceResponse(countries, PhoneNumbers.regions(countries),
                Arrays.stream(GroupCategory.values())
                        .map(category -> new Option(category.name(), category.getLabel(), null)).toList(),
                Arrays.stream(ContactVisibility.values())
                        .map(who -> new Option(who.name(), who.getLabel(), who.getHint())).toList());
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public ConfirmationResponse register(@RequestBody RegistrationForm form) {
        return confirmations.describe(registration.register(form));
    }

    /**
     * Checks the code. The right one finishes the registration and signs in.
     * @param id the confirmation
     * @param body the typed code
     * @param request the request, for the session's address and client name
     * @return the session token and the account
     */
    @PostMapping("/registrations/{id}/confirm")
    public ResponseEntity<Object> confirm(@PathVariable String id, @RequestBody CodeRequest body,
                                          HttpServletRequest request) {
        PhoneCode code = require(id);
        Outcome outcome = registration.confirm(code, body.code(),
                ServletUriComponentsBuilder.fromContextPath(request).toUriString());
        if (outcome != Outcome.CONFIRMED) {
            throw new IllegalArgumentException(PhoneCodeMessages.of(outcome, code));
        }
        return signIn.complete(userService.findByLogin(code.getUserLogin()), request);
    }

    /**
     * Sends a new code, unless the last one went out too recently.
     * @param id the confirmation
     * @return the confirmation, with the time until the next one
     */
    @PostMapping("/registrations/{id}/resend")
    public ConfirmationResponse resend(@PathVariable String id) {
        PhoneCode code = require(id);
        if (!registration.resend(code)) {
            throw new IllegalArgumentException("You can ask for a new code in "
                    + phoneVerification.secondsUntilResend(code) + " s.");
        }
        return confirmations.describe(require(id));
    }

    @DeleteMapping("/registrations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable String id) {
        registration.pendingCode(id).ifPresent(phoneVerification::cancelRegistration);
    }

    private PhoneCode require(String id) {
        return registration.pendingCode(id)
                .orElseThrow(() -> new ResourceNotFoundException("This registration is no longer waiting for a code."));
    }
}
