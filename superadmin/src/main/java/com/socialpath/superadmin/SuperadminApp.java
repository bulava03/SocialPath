package com.socialpath.superadmin;

import atlantafx.base.theme.PrimerLight;
import com.socialpath.superadmin.data.LocalAddress;
import com.socialpath.superadmin.ui.MainWindow;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

/** The application: finds out where the databases are and opens the window. */
public class SuperadminApp extends Application {

    private MainWindow window;

    @Override
    public void start(Stage stage) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        window = new MainWindow(LocalAddress.of("SUPERADMIN_MYSQL", "127.0.0.1:3307"),
                LocalAddress.of("SUPERADMIN_MONGO", "127.0.0.1:27018"));
        stage.setTitle("SocialPath Superadmin");
        stage.setMinWidth(520);
        stage.setMinHeight(480);
        stage.setScene(sceneOf(window));
        stage.show();
    }

    /**
     * Puts the window's contents into a scene with the program's look.
     * @param window the contents
     * @return the scene
     */
    public static Scene sceneOf(MainWindow window) {
        Scene scene = new Scene(window, 820, 680);
        scene.getStylesheets().add(Objects.requireNonNull(SuperadminApp.class.getResource("app.css")).toExternalForm());
        return scene;
    }

    @Override
    public void stop() {
        if (window != null) {
            window.close();
        }
    }
}
