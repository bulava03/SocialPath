package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.RegistrationApi;
import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.UserSummary;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/** Entering the code sent to the phone, the last step before signing in. */
class ConfirmView extends VBox {

    private final RegistrationApi api;
    private final BackgroundTasks tasks;
    private final FormMessage message = new FormMessage();
    private final TextField code = new TextField();

    /**
     * Creates the screen.
     * @param api the requests
     * @param confirmation the code that was sent
     * @param tasks runs the requests
     * @param browser opens a path of the server in the browser
     * @param onSignedIn receives the account once the code is right
     * @param onLeave goes back to signing in
     */
    ConfirmView(RegistrationApi api, Confirmation confirmation, BackgroundTasks tasks, Consumer<String> browser,
                Consumer<UserSummary> onSignedIn, Runnable onLeave) {
        this.api = api;
        this.tasks = tasks;
        setSpacing(8);
        code.getStyleClass().add("code-field");
        Button confirm = Ui.wideButton("Confirm", "primary",
                () -> run(() -> api.confirm(confirmation.id(), code.getText()), onSignedIn));
        confirm.setDefaultButton(true);
        VBox.setMargin(confirm, new Insets(8, 0, 0, 0));
        getChildren().addAll(Ui.label("Confirm your phone", "form-title"),
                Ui.label("We sent a 6-digit code to " + confirmation.phone() + ".", "form-subtitle"),
                Ui.fieldName("Code", code), code, message, confirm);
        if (confirmation.demoInbox() != null) {
            getChildren().add(demoPhone(() -> browser.accept(confirmation.demoInbox())));
        }
        HBox actions = new HBox(12, Ui.link("Send the code again",
                () -> run(() -> api.resend(confirmation.id()), sent -> {
                    setDisable(false);
                    message.info("A new code is on its way.");
                })));
        if (confirmation.newAccount()) {
            actions.getChildren().add(Ui.link("Wrong number? Start over", () -> run(() -> {
                api.cancel(confirmation.id());
                return confirmation;
            }, cancelled -> onLeave.run())));
        } else {
            actions.getChildren().add(Ui.link("Back", onLeave));
        }
        actions.setAlignment(Pos.CENTER);
        getChildren().add(actions);
    }

    /**
     * No operator stands behind a demo server: its messages are on a page.
     * @param open opens the page
     * @return the note with the link
     */
    static HBox demoPhone(Runnable open) {
        HBox note = new HBox(6, Ui.label("Demo mode: no real SMS is sent.", "form-hint"),
                Ui.link("Open the demo phone", open));
        note.setAlignment(Pos.CENTER_LEFT);
        return note;
    }

    private <T> void run(java.util.concurrent.Callable<T> request, Consumer<T> onSuccess) {
        message.clear();
        setDisable(true);
        tasks.run(request, onSuccess, error -> {
            setDisable(false);
            message.error(Ui.messageOf(error));
        });
    }
}
