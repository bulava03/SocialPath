package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ApiClient;
import com.socialpath.desktop.api.ConfirmationRequiredException;
import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.UserSummary;
import com.socialpath.desktop.settings.ServerAddress;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

/** Signing in. */
class LoginView extends VBox {

    private final TextField login = new TextField();
    private final PasswordField password = new PasswordField();
    private final FormMessage message = new FormMessage();

    /** Where the screen leads. */
    interface Exits {

        void signedIn(UserSummary user);

        void confirm(Confirmation confirmation);

        void signUp();

        void changeServer();
    }

    LoginView(ApiClient client, BackgroundTasks tasks, ServerAddress server, String notice, Exits exits) {
        setSpacing(8);
        Button signIn = Ui.wideButton("Sign in", "primary", () -> signIn(client, tasks, exits));
        signIn.setDefaultButton(true);
        VBox.setMargin(signIn, new Insets(8, 0, 0, 0));
        HBox toSignUp = new HBox(Ui.label("New to SocialPath?", "muted"), Ui.link("Sign up", exits::signUp));
        HBox toServer = new HBox(Ui.label(server.toString(), "form-hint"), Ui.link("Change server", exits::changeServer));
        toServer.getStyleClass().add("form-hint");
        for (HBox row : new HBox[] {toSignUp, toServer}) {
            row.setAlignment(Pos.CENTER);
            row.setSpacing(6);
        }
        VBox.setMargin(toSignUp, new Insets(10, 0, 0, 0));

        var title = Ui.label("Welcome back", "form-title");
        var subtitle = Ui.label("Sign in to see what your friends are up to.", "form-subtitle");
        for (var line : new javafx.scene.control.Label[] {title, subtitle}) {
            line.setMaxWidth(Double.MAX_VALUE);
            line.setAlignment(Pos.CENTER);
            line.setTextAlignment(TextAlignment.CENTER);
        }
        getChildren().addAll(title, subtitle,
                Ui.fieldName("Login or phone number", login), login,
                Ui.label("A phone number with + and the country code.", "form-hint"),
                Ui.fieldName("Password", password), password, message, signIn, toSignUp, toServer);
        if (notice != null) {
            message.info(notice);
        }
    }

    private void signIn(ApiClient client, BackgroundTasks tasks, Exits exits) {
        if (login.getText().isBlank() || password.getText().isEmpty()) {
            message.error("Enter your login and password.");
            return;
        }
        message.clear();
        setDisable(true);
        String typedLogin = login.getText().strip();
        String typedPassword = password.getText();
        tasks.run(() -> client.login(typedLogin, typedPassword), exits::signedIn, error -> {
            setDisable(false);
            if (error instanceof ConfirmationRequiredException required) {
                exits.confirm(required.getConfirmation());
                return;
            }
            message.error(Ui.messageOf(error));
            password.requestFocus();
            password.selectAll();
        });
    }
}
