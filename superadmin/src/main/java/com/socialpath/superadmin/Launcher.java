package com.socialpath.superadmin;

import javafx.application.Application;

/**
 * Starts the program. A main class that extends Application only runs with
 * JavaFX on the module path; this one also runs from an ordinary class path.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(SuperadminApp.class, args);
    }
}
