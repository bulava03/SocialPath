package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.RegistrationApi;
import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.Reference;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.Map;
import java.util.function.Consumer;

/** Signing up. */
class RegistrationView extends VBox {

    private final FormMessage message = new FormMessage();
    private final TextField login = new TextField();
    private final PasswordField password = new PasswordField();
    private final PersonForm form;

    RegistrationView(RegistrationApi api, Reference reference, BackgroundTasks tasks,
                     Consumer<Confirmation> onRegistered, Runnable onSignIn) {
        setSpacing(8);
        form = new PersonForm(reference);
        form.row("Login", login);
        form.row("Password", password);
        form.addNames();
        form.addPhone();
        form.addEmail();
        form.addAbout();

        Button signUp = Ui.button("Sign up", "primary", () -> register(api, tasks, onRegistered));
        signUp.setDefaultButton(true);
        form.hint(signUp);
        HBox toSignIn = new HBox(6, Ui.label("Already have an account?", "muted"), Ui.link("Sign in", onSignIn));
        toSignIn.setAlignment(Pos.CENTER);
        getChildren().addAll(Ui.label("Create your account", "form-title"),
                Ui.label("Login, password, first name, phone and email are required. The rest is optional. "
                        + "We will send a code to the phone to confirm it.", "form-subtitle"),
                message, form, toSignIn);
    }

    private void register(RegistrationApi api, BackgroundTasks tasks, Consumer<Confirmation> onRegistered) {
        Map<String, String> values = form.values();
        values.put("login", login.getText().strip());
        values.put("password", password.getText());
        message.clear();
        setDisable(true);
        tasks.run(() -> api.register(values), onRegistered, error -> {
            setDisable(false);
            message.error(Ui.messageOf(error));
            // The form is long: bring the message at its top into sight.
            Pages.scrollToTop(this);
        });
    }
}
