package com.socialpath.desktop;

import atlantafx.base.theme.PrimerLight;
import com.socialpath.desktop.settings.AppSettings;
import com.socialpath.desktop.settings.SavedSession;
import com.socialpath.desktop.ui.AppWindow;
import com.socialpath.desktop.ui.BackgroundTasks;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.Objects;

/** The application: puts the parts together and opens the window. */
public class SocialPathApp extends Application {

    private final BackgroundTasks tasks = new BackgroundTasks(Platform::runLater);
    private AppWindow window;

    @Override
    public void start(Stage stage) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        Path settings = AppSettings.defaultFile();
        window = new AppWindow(new AppSettings(settings), new SavedSession(settings.resolveSibling("session.properties")),
                tasks, address -> getHostServices().showDocument(address));

        Scene scene = new Scene(window, 1200, 800);
        scene.getStylesheets().add(Objects.requireNonNull(SocialPathApp.class.getResource("app.css")).toExternalForm());

        stage.setTitle("SocialPath");
        stage.setMinWidth(480);
        stage.setMinHeight(520);
        stage.setScene(scene);
        window.open();
        stage.show();
    }

    @Override
    public void stop() {
        window.close();
        tasks.close();
    }
}
