package com.socialpath.desktop;

import atlantafx.base.theme.PrimerLight;
import com.socialpath.desktop.api.ApiClient;
import com.socialpath.desktop.settings.AppSettings;
import com.socialpath.desktop.ui.BackgroundTasks;
import com.socialpath.desktop.ui.ServerView;
import com.socialpath.desktop.ui.ServerViewModel;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

/** The application window: puts the parts together and shows the first screen. */
public class SocialPathApp extends Application {

    private final BackgroundTasks tasks = new BackgroundTasks(Platform::runLater);

    @Override
    public void start(Stage stage) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        AppSettings settings = new AppSettings(AppSettings.defaultFile());
        ServerViewModel server = new ServerViewModel(settings, address -> new ApiClient(address).checkServer(), tasks);

        Scene scene = new Scene(new ServerView(server), 1000, 700);
        scene.getStylesheets().add(Objects.requireNonNull(SocialPathApp.class.getResource("app.css")).toExternalForm());

        stage.setTitle("SocialPath");
        stage.setMinWidth(480);
        stage.setMinHeight(520);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        tasks.close();
    }
}
