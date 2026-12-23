package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.AccountBlockedException;
import com.socialpath.desktop.api.ApiClient;
import com.socialpath.desktop.api.ApiException;
import com.socialpath.desktop.api.ModerationApi;
import com.socialpath.desktop.api.RegistrationApi;
import com.socialpath.desktop.api.ServerUnavailableException;
import com.socialpath.desktop.api.ThemeApi;
import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.Themes;
import com.socialpath.desktop.model.UserSummary;
import com.socialpath.desktop.settings.SavedSession;
import com.socialpath.desktop.settings.SavedTheme;
import com.socialpath.desktop.settings.ServerAddress;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** What the window shows: signing in or up, or the pages of the signed-in user. */
public class AppWindow extends StackPane {

    private static final double NARROW = 440;
    private static final double WIDE = 640;

    private final BackgroundTasks tasks;
    private final Consumer<String> browser;
    private final BooleanSupplier deviceIsDark;
    private final ApiClient client;
    private final Backdrop backdrop = new Backdrop();
    private final ThemeKeeper themes;
    private MainView main;

    /**
     * What the main screen starts with.
     * @param user the account
     * @param themes its themes, or null when they could not be loaded
     * @param deviceIsDark how the computer is set
     */
    private record Start(UserSummary user, Themes themes, boolean deviceIsDark) {
    }

    /**
     * Creates the window's content.
     * @param server the server
     * @param savedSession the session kept from the last time
     * @param savedTheme the colors kept from the last time
     * @param tasks runs requests
     * @param browser opens an address in the default browser
     * @param deviceIsDark tells whether the computer is set to dark windows; asked in the background
     */
    public AppWindow(ServerAddress server, SavedSession savedSession, SavedTheme savedTheme, BackgroundTasks tasks,
                     Consumer<String> browser, BooleanSupplier deviceIsDark) {
        this.client = new ApiClient(server, savedSession.token(server).orElse(null),
                token -> savedSession.save(server, token));
        this.tasks = tasks;
        this.browser = browser;
        this.deviceIsDark = deviceIsDark;
        themes = new ThemeKeeper(new ThemePainter(this, backdrop), tasks, savedTheme, deviceIsDark);
        getChildren().add(backdrop);
    }

    /** The window has come to the front: the computer may have been set to dark or light meanwhile. */
    public void activated() {
        themes.followDevice();
    }

    /** Continues where the user left: signed in, or at the sign-in screen. */
    public void open() {
        if (!client.hasToken()) {
            signIn(null);
            return;
        }
        themes.beginAsBefore();
        StackPane plate = new StackPane(Ui.spinner());
        plate.getStyleClass().add("waiting");
        BorderPane waiting = new BorderPane(plate);
        waiting.getStyleClass().add("page");
        show(waiting);
        tasks.run(() -> start(client.me()), this::showMain, this::failToContinue);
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
                enter(user);
            }

            @Override
            public void confirm(Confirmation confirmation) {
                AppWindow.this.confirm(confirmation);
            }

            @Override
            public void blocked(AccountBlockedException block) {
                AppWindow.this.blocked(block);
            }

            @Override
            public void signUp() {
                AppWindow.this.signUp();
            }
        })));
    }

    /**
     * Shows a user who cannot sign in what has been decided about them, and takes appeals.
     * @param block the answer to signing in
     */
    private void blocked(AccountBlockedException block) {
        ModerationApi api = new ModerationApi(client.withPass(block.getAppealPass()));
        setDisable(true);
        tasks.run(api::decisions, decisions -> {
            setDisable(false);
            FormMessage message = new FormMessage();
            message.error(block.getMessage());
            VBox list = DecisionList.of(decisions, api, (request, onSuccess, onError) -> tasks.run(() -> {
                request.run();
                return true;
            }, done -> onSuccess.run(), error -> onError.accept(Ui.messageOf(error))), () -> blocked(block));
            var back = Ui.link("Back to signing in", () -> signIn(null));
            show(new GuestPage(WIDE, message, list, back));
        }, error -> {
            setDisable(false);
            signIn(Ui.messageOf(error));
        });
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
                path -> browser.accept(client.link(path)), this::enter, () -> signIn(null))));
    }

    // The theme comes with the account, so the pages appear in it at once.
    private Start start(UserSummary user) {
        try {
            return new Start(user, new ThemeApi(client).themes(), deviceIsDark.getAsBoolean());
        } catch (ApiException | ServerUnavailableException e) {
            return new Start(user, null, false);
        }
    }

    private void enter(UserSummary user) {
        setDisable(true);
        tasks.run(() -> start(user), start -> {
            setDisable(false);
            showMain(start);
        }, error -> {
            setDisable(false);
            showMain(new Start(user, null, false));
        });
    }

    private void showMain(Start start) {
        Session session = new Session(client, start.user(), tasks, browser, this::sessionEnded);
        themes.begin(session, start.themes(), start.deviceIsDark());
        MainView view = new MainView(session, this::signOut);
        show(view);
        main = view;
    }

    private void signOut() {
        close();
        themes.end();
        ApiClient leaving = client;
        // Signed out here at once, whether or not the server can be told.
        tasks.run(() -> {
            leaving.logout();
            return true;
        }, done -> signIn(null), error -> signIn(null));
    }

    private void sessionEnded() {
        client.forgetToken();
        themes.end();
        signIn("Your session has ended. Please sign in again.");
    }

    private void show(Node screen) {
        close();
        getChildren().setAll(backdrop, screen);
    }
}
