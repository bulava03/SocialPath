package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Contacts;
import com.socialpath.desktop.model.SignedInDevice;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** Security: the password, confirming the phone and email, signed-in devices, themes. */
final class SecurityPage extends VBox {

    private final Session session;
    private final Navigator navigator;
    private final VBox content = new VBox(8);
    private final FormMessage message = new FormMessage();

    static Page of(Session session, Navigator navigator, SecurityTab tab) {
        Page page = new Page(session);
        page.show(new SecurityPage(session, navigator, tab));
        return page;
    }

    private SecurityPage(Session session, Navigator navigator, SecurityTab tab) {
        this.session = session;
        this.navigator = navigator;
        getStyleClass().add("form-card");
        setMaxWidth(tab == SecurityTab.APPEARANCE ? 780 : 680);
        setMaxHeight(USE_PREF_SIZE);
        HBox tabs = new HBox();
        tabs.getStyleClass().add("tabs");
        for (SecurityTab each : SecurityTab.values()) {
            Button button = Ui.button(each.title(), "tab", () -> navigator.openSecurity(each));
            if (each == tab) {
                button.getStyleClass().add("active");
            }
            tabs.getChildren().add(button);
        }
        getChildren().addAll(tabs, content);
        switch (tab) {
            case PASSWORD -> showPassword();
            case PHONE -> loadContacts(this::showPhone, "");
            case EMAIL -> loadContacts(this::showEmail, "");
            case SESSIONS -> loadSessions();
            case APPEARANCE -> loadThemes();
        }
    }

    private void showPassword() {
        PasswordField old = new PasswordField();
        PasswordField password = new PasswordField();
        PasswordField repeated = new PasswordField();
        Button save = Ui.wideButton("Save", "primary", () -> send(() ->
                session.account().changePassword(old.getText(), password.getText(), repeated.getText()), () -> {
                    List.of(old, password, repeated).forEach(TextField::clear);
                    message.info("The password has been changed. Other sessions were ended.");
                }));
        save.setDefaultButton(true);
        VBox.setMargin(save, new Insets(8, 0, 0, 0));
        show("Change password", "Every other device is signed out when the password changes.",
                narrow(Ui.fieldName("Old password", old), old, Ui.fieldName("New password", password), password,
                        Ui.label("8 to 20 characters.", "form-hint"),
                        Ui.fieldName("Repeat new password", repeated), repeated, message, save));
    }

    private void loadContacts(java.util.function.Consumer<Contacts> show, String notice) {
        content.getChildren().setAll(Ui.spinner());
        session.run(() -> session.account().contacts(), contacts -> {
            if (notice.isEmpty()) {
                message.clear();
            } else {
                message.info(notice);
            }
            show.accept(contacts);
        }, this::showFailure);
    }

    private void showPhone(Contacts contacts) {
        VBox parts = new VBox(12, message);
        if (contacts.phone() == null) {
            parts.getChildren().addAll(
                    Ui.label("Your profile has no number that can be confirmed.", "form-hint"),
                    Ui.link("Add it", navigator::openProfileForm));
        } else {
            parts.getChildren().add(status(contacts.phone(), contacts.phoneConfirmed()));
        }
        if (contacts.pendingPhone() != null) {
            parts.getChildren().add(pendingPhone(contacts));
        } else {
            if (contacts.phone() != null && !contacts.phoneConfirmed()) {
                parts.getChildren().add(Ui.button("Send a code", "primary", this::sendCode));
            }
            parts.getChildren().addAll(
                    Ui.label("To use another number, change it in your profile: a code goes to it, "
                            + "and you enter it here.", "form-hint"),
                    Ui.link("Open my profile", navigator::openProfileForm));
        }
        show("Phone number", "Your number signs you in instead of the login, with the same password.", parts);
    }

    private Node pendingPhone(Contacts contacts) {
        TextField code = new TextField();
        code.getStyleClass().add("code-field");
        Button confirm = Ui.wideButton("Confirm", "primary", () -> send(
                () -> session.account().confirmPhone(code.getText()), () -> loadContacts(this::showPhone,
                        "The number is confirmed. You can sign in with it now.")));
        confirm.setDefaultButton(true);
        VBox pending = narrow(Ui.label("New number " + contacts.pendingPhone() + ": enter the code sent to it. "
                        + "Until then the number above stays."),
                Ui.fieldName("Code from the SMS", code), code, confirm,
                Ui.link("Send the code again", this::sendCode));
        if (contacts.demoInbox() != null) {
            pending.getChildren().add(ConfirmView.demoPhone(() -> session.browsePath(contacts.demoInbox())));
        }
        return pending;
    }

    private void sendCode() {
        send(() -> session.account().sendPhoneCode(), () -> loadContacts(this::showPhone, "A code is on its way."));
    }

    private void showEmail(Contacts contacts) {
        VBox parts = new VBox(12, message, status(contacts.email(), contacts.emailConfirmed()));
        if (contacts.emailConfirmed()) {
            parts.getChildren().addAll(
                    Ui.label("To use another address, change it in your profile and confirm it again.", "form-hint"),
                    Ui.link("Open my profile", navigator::openProfileForm));
        } else {
            parts.getChildren().addAll(
                    Ui.label("Until it is confirmed the address cannot be used to sign in, and only you see it. "
                            + "Open the link in the letter to confirm it.", "form-hint"),
                    Ui.button("Send confirmation link", "primary", () -> send(
                            () -> session.account().sendEmailLink(), () -> loadContacts(this::showEmail,
                                    "A confirmation link is on its way. It works for 24 hours."))),
                    Ui.link("I have opened the link", () -> loadContacts(this::showEmail, "")));
            if (!Ui.isBlank(contacts.mailInbox())) {
                parts.getChildren().add(new HBox(6, Ui.label("Demo mode: letters go to a test inbox.", "form-hint"),
                        Ui.link("Open the test inbox", () -> session.browse(contacts.mailInbox()))));
            }
        }
        show("Email", "A confirmed address signs you in instead of the login, with the same password.", parts);
    }

    private static Node status(String contact, boolean confirmed) {
        HBox status = new HBox(10, Ui.label(contact, "contact"), confirmed ? Ui.label("Confirmed", "badge")
                : Ui.label("Not confirmed", "badge-pending"));
        status.setAlignment(Pos.CENTER_LEFT);
        return status;
    }

    private void loadThemes() {
        content.getChildren().setAll(Ui.spinner());
        session.run(() -> session.theme().themes(), themes -> {
            session.themes().show(themes);
            show("Appearance", "Your theme follows your account: on the site and in the desktop app.",
                    new AppearanceView(session, themes));
        }, this::showFailure);
    }

    private void loadSessions() {
        content.getChildren().setAll(Ui.spinner());
        session.run(() -> session.account().sessions(), this::showSessions, this::showFailure);
    }

    private void showSessions(List<SignedInDevice> devices) {
        VBox parts = new VBox(10, message);
        devices.forEach(device -> parts.getChildren().add(row(device)));
        if (devices.size() > 1) {
            parts.getChildren().add(Ui.button("End all other sessions", "undo", () -> send(
                    () -> session.account().endOtherSessions(), this::loadSessions)));
        }
        HBox credit = new HBox(4, Ui.label("IP locations by", "form-hint"),
                Ui.link("DB-IP", () -> session.browse("https://db-ip.com")));
        credit.setAlignment(Pos.CENTER_LEFT);
        parts.getChildren().add(credit);
        show("Active sessions", "Devices signed in to this account.", parts);
    }

    private Node row(SignedInDevice device) {
        HBox name = new HBox(8, Ui.label(device.browser() + " on " + device.os(), "session-device"));
        name.setAlignment(Pos.CENTER_LEFT);
        if (device.current()) {
            name.getChildren().add(Ui.label("This device", "badge"));
        }
        String place = device.location() == null ? "Unknown location" : device.location();
        VBox about = new VBox(3, name, Ui.label(place + " · " + device.ip(), "list-meta"),
                Ui.label("Signed in " + Ui.dateTime(device.createdAt()) + " · " + (device.current() ? "Active now"
                        : "Last active " + Ui.dateTime(device.lastSeenAt())), "list-meta"));
        about.setMinWidth(0);
        HBox.setHgrow(about, Priority.ALWAYS);
        HBox row = new HBox(about);
        row.getStyleClass().add("session-row");
        if (!device.current()) {
            row.getChildren().add(Ui.button("End", "undo", () -> send(
                    () -> session.account().endSession(device.id()), this::loadSessions)));
        }
        return row;
    }

    private static VBox narrow(Node... parts) {
        VBox form = new VBox(8, parts);
        form.setMaxWidth(420);
        return form;
    }

    private void show(String title, String subtitle, Node parts) {
        content.getChildren().setAll(Ui.label(title, "form-title"), Ui.label(subtitle, "form-subtitle"), parts);
    }

    private void showFailure(String error) {
        message.error(error);
        content.getChildren().setAll(message, Ui.button("Retry", "soft", navigator::reload));
    }

    private void send(Runnable request, Runnable onDone) {
        message.clear();
        content.setDisable(true);
        session.run(request, () -> {
            content.setDisable(false);
            onDone.run();
        }, error -> {
            content.setDisable(false);
            message.error(error);
        });
    }
}
