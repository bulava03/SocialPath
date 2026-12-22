package com.socialpath.desktop;

import atlantafx.base.theme.PrimerLight;
import com.socialpath.desktop.settings.AppConfig;
import com.socialpath.desktop.settings.DeviceTheme;
import com.socialpath.desktop.settings.SavedSession;
import com.socialpath.desktop.settings.SavedTheme;
import com.socialpath.desktop.ui.AppWindow;
import com.socialpath.desktop.ui.BackgroundTasks;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/** The application: puts the parts together and opens the window. */
public class SocialPathApp extends Application {

    private final BackgroundTasks tasks = new BackgroundTasks(Platform::runLater);
    private AppWindow window;

    @Override
    public void start(Stage stage) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        window = new AppWindow(AppConfig.server(), new SavedSession(AppConfig.folder().resolve("session.properties")),
                new SavedTheme(AppConfig.folder().resolve("theme.json")),
                tasks, address -> getHostServices().showDocument(address), DeviceTheme::isDark);

        // On a small screen the window takes what there is, with room for its title bar.
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(window, Math.min(1200, screen.getWidth() - 20), Math.min(800, screen.getHeight() - 50));
        scene.getStylesheets().add(Objects.requireNonNull(SocialPathApp.class.getResource("app.css")).toExternalForm());

        stage.setTitle("SocialPath");
        stage.getIcons().addAll(icons());
        stage.setMinWidth(480);
        stage.setMinHeight(520);
        stage.setScene(scene);
        stage.focusedProperty().addListener((property, before, focused) -> {
            if (focused) {
                window.activated();
            }
        });
        window.open();
        stage.show();
    }

    /**
     * The window's icon in several sizes; the system takes the one it needs.
     * @return the pictures
     */
    public static List<Image> icons() {
        return IntStream.of(16, 32, 48, 256).mapToObj(size -> new Image(Objects.requireNonNull(
                SocialPathApp.class.getResourceAsStream("icon-" + size + ".png")))).toList();
    }

    @Override
    public void stop() {
        window.close();
        tasks.close();
    }
}
