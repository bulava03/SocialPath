package com.socialpath.web.rest.api;

import com.socialpath.dto.api.ConfirmationResponse;
import com.socialpath.entity.PhoneCode;
import com.socialpath.entity.User;
import com.socialpath.service.PhoneVerificationService;
import com.socialpath.service.UserService;
import com.socialpath.sms.DemoSmsGateway;
import com.socialpath.validation.PhoneNumbers;
import com.socialpath.web.DemoSmsController;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Describes a waiting phone code to API clients. */
@Component
@RequiredArgsConstructor
class Confirmations {

    private final UserService userService;
    private final PhoneVerificationService phoneVerification;
    private final DemoSmsGateway demoSms;

    ConfirmationResponse describe(PhoneCode code) {
        User user = userService.findByLogin(code.getUserLogin());
        return new ConfirmationResponse(code.getId(), PhoneNumbers.formatInternational(code.getPhone()),
                phoneVerification.secondsUntilResend(code), user != null && user.getPendingSince() != null,
                demoInbox(code));
    }

    String demoInbox(PhoneCode code) {
        return demoSms.isInboxEnabled() ? DemoSmsController.inboxLink(code.getPhone()) : null;
    }
}
