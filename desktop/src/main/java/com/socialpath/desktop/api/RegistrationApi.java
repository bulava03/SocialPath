package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.Reference;
import com.socialpath.desktop.model.UserSummary;

import java.util.Map;

/** Signing up and confirming the phone number. */
public class RegistrationApi {

    private static final String REGISTRATIONS = "/api/registrations";

    private final ApiClient client;

    public RegistrationApi(ApiClient client) {
        this.client = client;
    }

    public Reference reference() {
        return client.get("/api/reference", Reference.class);
    }

    public Confirmation register(Map<String, String> form) {
        return client.post(REGISTRATIONS, form, Confirmation.class);
    }

    /**
     * Enters the code; the right one signs in.
     * @param id the confirmation
     * @param code the typed code
     * @return the account
     */
    public UserSummary confirm(String id, String code) {
        return client.signIn(path(id) + "/confirm", Map.of("code", code));
    }

    public Confirmation resend(String id) {
        return client.post(path(id) + "/resend", null, Confirmation.class);
    }

    public void cancel(String id) {
        client.delete(path(id));
    }

    private static String path(String id) {
        return REGISTRATIONS + "/" + ApiClient.encode(id);
    }
}
