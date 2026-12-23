package com.socialpath.desktop.ui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/** The bell in the header with the number of unread notifications, asked for every half a minute. */
class Bell extends StackPane {

    private static final Duration EVERY = Duration.seconds(30);
    private static final String SHAPE = "M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.73 21a2 2 0 0 1-3.46 0";

    private final Session session;
    private final Label count = new Label();
    private final Timeline checks = new Timeline(new KeyFrame(EVERY, event -> check()));

    Bell(Session session, Navigator navigator) {
        this.session = session;
        SVGPath shape = new SVGPath();
        shape.setContent(SHAPE);
        shape.getStyleClass().add("bell-icon");
        Button button = Ui.button("", "header-button", () -> navigator.openNotifications(this::check));
        button.setGraphic(shape);
        button.setTooltip(new Tooltip("Notifications"));
        button.setAccessibleText("Notifications");
        count.getStyleClass().add("bell-count");
        count.setMouseTransparent(true);
        setAlignment(count, Pos.TOP_RIGHT);
        getChildren().addAll(button, count);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        show(0);
        checks.setCycleCount(Timeline.INDEFINITE);
        checks.play();
        check();
    }

    private void check() {
        session.run(session.moderation()::overview, now -> show(now.unread()), error -> { });
    }

    private void show(int unread) {
        count.setText(String.valueOf(unread));
        Ui.show(count, unread > 0);
    }

    void close() {
        checks.stop();
    }
}
