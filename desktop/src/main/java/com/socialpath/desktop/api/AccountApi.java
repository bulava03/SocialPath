package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Contacts;
import com.socialpath.desktop.model.ProfileForm;
import com.socialpath.desktop.model.SignedInDevice;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** The signed-in user's own account. */
public class AccountApi {

    private final ApiClient client;

    public AccountApi(ApiClient client) {
        this.client = client;
    }

    public ProfileForm profile() {
        return client.get("/api/me/profile", ProfileForm.class);
    }

    /**
     * Saves the profile.
     * @param form the fields
     * @param avatar a new avatar, or null
     * @return what has to be confirmed now
     */
    public ProfileForm.Saved saveProfile(Map<String, String> form, Path avatar) {
        MultipartBody body = new MultipartBody().file("file", avatar);
        form.forEach(body::text);
        return client.upload("/api/me/profile", body, ProfileForm.Saved.class);
    }

    public void changePassword(String old, String password, String repeated) {
        client.post("/api/me/password",
                Map.of("oldPassword", old, "password", password, "confirmPassword", repeated));
    }

    public Contacts contacts() {
        return client.get("/api/me/contacts", Contacts.class);
    }

    public void sendPhoneCode() {
        client.post("/api/me/phone/code", null);
    }

    public void confirmPhone(String code) {
        client.post("/api/me/phone/confirm", Map.of("code", code));
    }

    public void sendEmailLink() {
        client.post("/api/me/email/link", null);
    }

    public List<SignedInDevice> sessions() {
        return client.getList("/api/me/sessions", SignedInDevice.class);
    }

    public void endSession(String id) {
        client.delete("/api/me/sessions/" + ApiClient.encode(id));
    }

    public void endOtherSessions() {
        client.delete("/api/me/sessions");
    }
}
