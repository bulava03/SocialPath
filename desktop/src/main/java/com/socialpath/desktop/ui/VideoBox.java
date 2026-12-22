package com.socialpath.desktop.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.util.Duration;

import java.nio.file.Path;

/** A video of a post. It is downloaded and played on request. */
class VideoBox extends VBox {

    private static final double MAX_HEIGHT = 520;
    private static final double WAITING_HEIGHT = 260;

    private final String id;
    private final Session session;
    private final StackPane screen = new StackPane();
    private MediaPlayer player;

    VideoBox(String id, Session session) {
        this.id = id;
        this.session = session;
        getStyleClass().add("video");
        screen.setMinHeight(WAITING_HEIGHT);
        getChildren().add(screen);
        screen.getChildren().setAll(Ui.button("\u25b6  Play video", "play", this::download));
        // Leaving the page, or the post, stops the sound too.
        sceneProperty().addListener((property, before, now) -> {
            if (now == null) {
                stop();
            }
        });
    }

    boolean isPlaying() {
        return player != null && player.getStatus() == MediaPlayer.Status.PLAYING;
    }

    private void download() {
        screen.getChildren().setAll(new Label("Loading the video…"));
        session.run(() -> session.videos().file(id), this::play, error -> screen.getChildren().setAll(
                new VBox(10, new Label(error), Ui.button("Retry", "play", this::download))));
    }

    private void play(Path file) {
        if (getScene() == null) {
            return;
        }
        try {
            player = new MediaPlayer(new Media(file.toUri().toString()));
        } catch (MediaException | LinkageError e) {
            // LinkageError: the system lacks a library the player needs.
            offerOtherPlayer(file);
            return;
        }
        player.setOnError(() -> offerOtherPlayer(file));
        MediaView view = new MediaView(player);
        view.setPreserveRatio(true);
        view.fitWidthProperty().bind(widthProperty());
        view.setFitHeight(MAX_HEIGHT);
        view.setOnMouseClicked(event -> toggle());
        screen.getChildren().setAll(view);
        getChildren().setAll(screen, controls());
        player.play();
    }

    private HBox controls() {
        Button toggle = Ui.button("Pause", "play", this::toggle);
        toggle.setMinWidth(70);
        player.statusProperty().addListener((property, before, now) ->
                toggle.setText(now == MediaPlayer.Status.PLAYING ? "Pause" : "Play"));
        Slider position = new Slider(0, 1, 0);
        HBox.setHgrow(position, Priority.ALWAYS);
        Label time = new Label();
        time.setMinWidth(90);
        time.setAlignment(Pos.CENTER_RIGHT);
        player.currentTimeProperty().addListener((property, before, now) -> {
            Duration total = player.getTotalDuration();
            time.setText(clock(now) + " / " + clock(total));
            if (!position.isPressed() && total != null && total.toMillis() > 0) {
                position.setValue(now.toMillis() / total.toMillis());
            }
        });
        position.setOnMouseReleased(event -> player.seek(player.getTotalDuration().multiply(position.getValue())));
        player.setOnEndOfMedia(() -> {
            player.pause();
            player.seek(Duration.ZERO);
        });
        Button sound = Ui.button("Mute", "play", () -> player.setMute(!player.isMute()));
        sound.textProperty().bind(player.muteProperty().map(muted -> muted ? "Unmute" : "Mute"));
        HBox controls = new HBox(toggle, position, time, sound);
        controls.getStyleClass().add("video-controls");
        return controls;
    }

    private void toggle() {
        if (isPlaying()) {
            player.pause();
        } else {
            player.play();
        }
    }

    private void offerOtherPlayer(Path file) {
        stop();
        VBox offer = new VBox(12, new Label("This video cannot be played here."),
                Ui.button("Open in another player", "play", () -> session.browse(file.toUri().toString())));
        offer.setAlignment(Pos.CENTER);
        screen.getChildren().setAll(offer);
        getChildren().setAll(screen);
    }

    private void stop() {
        if (player != null) {
            player.dispose();
            player = null;
            screen.getChildren().setAll(Ui.button("\u25b6  Play video", "play", this::download));
            getChildren().setAll(screen);
        }
    }

    static String clock(Duration duration) {
        if (duration == null || duration.isUnknown() || duration.isIndefinite()) {
            return "0:00";
        }
        long seconds = (long) duration.toSeconds();
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}
