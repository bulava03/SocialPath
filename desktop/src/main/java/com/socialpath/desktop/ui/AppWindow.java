package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ApiClient;
import com.socialpath.desktop.api.ApiException;
import com.socialpath.desktop.api.RegistrationApi;
import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.UserSummary;
import com.socialpath.desktop.settings.SavedSession;
import com.socialpath.desktop.settings.ServerAddress;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

import java.util.function.Consumer;

/** What the window shows: signing in or up, or the pages of the signed-in user. */
public class AppWindow extends StackPane {

    private static final double NARROW = 440;
    private static final double WIDE = 640;

    private final BackgroundTasks tasks;
    private final Consumer<String> browser;
    private final ApiClient client;
    private MainView main;

    /**
     * Creates the window's content.
     * @param server the server
     * @param savedSession the session kept from the last time
     * @param tasks runs requests
     * @param browser opens an address in the default browser
     */
    public AppWindow(ServerAddress server, SavedSession savedSession, BackgroundTasks tasks,
                     Consumer<String> browser) {
        this.client = new ApiClient(server, savedSession.token(server).orElse(null),
                token -> savedSession.save(server, token));
        this.tasks = tasks;
        this.browser = browser;
    }

    /** Continues where the user left: signed in, or at the sign-in screen. */
    public void open() {
        if (!client.hasToken()) {
            signIn(null);
            return;
        }
        StackPane plate = new StackPane(Ui.spinner());
        plate.getStyleClass().add("waiting");
        BorderPane waiting = new BorderPane(plate);
        waiting.getStyleClass().add("page");
        show(waiting);
        tasks.run(client::me, this::showMain, this::failToContinue);
    }

    /** Stops what the shown page keeps running. */
    public void close() {
        if (main != null) {
            main.close();
            main = null;
        }
    }

    private void failToContinue(Exception error) {
        if (error instanceof ApiException refused && refused.getStatus() == ApiClient.UNAUTHORIZED) {
            sessionEnded();
            return;
        }
        // The token stays: once the server is back, the user is still signed in.
        var retry = Ui.wideButton("Try again", "primary", this::open);
        FormMessage message = new FormMessage();
        message.error(Ui.messageOf(error));
        show(new GuestPage(NARROW, Ui.label("SocialPath is not available", "form-title"),
                message, retry));
    }

    private void signIn(String notice) {
        show(new GuestPage(NARROW, new LoginView(client, tasks, notice, new LoginView.Exits() {
            @Override
            public void signedIn(UserSummary user) {
                showMain(user);
            }

            @Override
            public void confirm(Confirmation confirmation) {
                AppWindow.this.confirm(confirmation);
            }

            @Override
            public void signUp() {
                AppWindow.this.signUp();
            }
        })));
    }

    private void signUp() {
        RegistrationApi api = new RegistrationApi(client);
        setDisable(true);
        tasks.run(api::reference, reference -> {
            setDisable(false);
            show(new GuestPage(WIDE, new RegistrationView(api, reference, tasks, this::confirm, () -> signIn(null))));
        }, error -> {
            setDisable(false);
            signIn(Ui.messageOf(error));
        });
    }

    private void confirm(Confirmation confirmation) {
        show(new GuestPage(NARROW, new ConfirmView(new RegistrationApi(client), confirmation, tasks,
                path -> browser.accept(client.link(path)), this::showMain, () -> signIn(null))));
    }

    private void showMain(UserSummary user) {
        Session session = new Session(client, user, tasks, browser, this::sessionEnded);
        MainView view = new MainView(session, this::signOut);
        show(view);
        main = view;
    }

    private void signOut() {
        close();
        ApiClient leaving = client;
        // Signed out here at once, whether or not the server can be told.
        tasks.run(() -> {
            leaving.logout();
            return true;
        }, done -> signIn(null), error -> signIn(null));
    }

    private void sessionEnded() {
        client.forgetToken();
        signIn("Your session has ended. Please sign in again.");
    }

    private void show(Node screen) {
        close();
        getChildren().setAll(screen);
    }
}
