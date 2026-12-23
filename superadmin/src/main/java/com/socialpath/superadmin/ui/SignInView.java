package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.AdminStore;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** Asks for the password; the database itself checks it. */
class SignInView extends VBox {

    SignInView(Tasks tasks, Function<String, AdminStore> connect, BiConsumer<AdminStore, String> onSignedIn) {
        super(10);
        getStyleClass().addAll("panel", "sign-in");
        setMaxSize(400, USE_PREF_SIZE);
        PasswordField password = new PasswordField();
        Label name = new Label("Password");
        name.getStyleClass().add("field-name");
        name.setLabelFor(password);
        Message message = new Message();
        Button signIn = Ui.button("Sign in", "primary", () -> {
            String typed = password.getText();
            if (typed.isEmpty()) {
                message.error("Enter the password.");
                return;
            }
            setDisable(true);
            message.info("Connecting…");
            AdminStore store = connect.apply(typed);
            tasks.run(store::all, admins -> onSignedIn.accept(store, typed), error -> {
                setDisable(false);
                password.clear();
                password.requestFocus();
                message.error(error);
            });
        });
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setDefaultButton(true);
        getChildren().addAll(Ui.label("Sign in", "title"), name, password, message, signIn);
    }
}
