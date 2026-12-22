package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The form for a new post or a reply: text, photos or a video. */
class Composer extends VBox {

    private static final double PREVIEW = 80;

    /** Sends what was written. */
    @FunctionalInterface
    interface Publisher {

        Post publish(String text, List<Path> media);
    }

    private final Session session;
    private final Publisher publisher;
    private final Consumer<Post> onPublished;
    private final TextArea text = new TextArea();
    private final FlowPane previews = new FlowPane(8, 8);
    private final FormMessage message = new FormMessage();
    private final List<Path> media = new ArrayList<>();

    private Composer(Session session, String prompt, int rows, Publisher publisher, Consumer<Post> onPublished) {
        this.session = session;
        this.publisher = publisher;
        this.onPublished = onPublished;
        getStyleClass().add("composer");
        text.setPromptText(prompt);
        text.setAccessibleText(prompt);
        text.setWrapText(true);
        text.setPrefRowCount(rows);
        text.setMinHeight(rows * 26 + 22);
        // Ctrl+Enter publishes; Enter alone starts a new line.
        text.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER && event.isShortcutDown()) {
                event.consume();
                publish();
            }
        });
        Ui.show(previews, false);
        acceptDroppedFiles();
    }

    static Composer forPost(Session session, Publisher publisher, Consumer<Post> onPublished) {
        Composer composer = new Composer(session, "What's new?", 2, publisher, onPublished);
        composer.getStyleClass().add("surface");
        Avatar avatar = new Avatar(44, session.userProperty().get().imageId(), session.images());
        VBox fields = new VBox(10, composer.fields());
        HBox.setHgrow(fields, Priority.ALWAYS);
        composer.getChildren().add(new HBox(12, avatar, fields));
        return composer;
    }

    static Composer forReply(Session session, Publisher publisher, Consumer<Post> onPublished) {
        Composer composer = new Composer(session, "Write your comment here...", 2, publisher, onPublished);
        composer.getStyleClass().add("reply");
        composer.getChildren().addAll(composer.fields());
        return composer;
    }

    private Node[] fields() {
        HBox actions = new HBox(10, Ui.button("Add media", "soft", this::chooseFiles), Ui.spacer(),
                Ui.button("Publish", "primary", this::publish));
        actions.setAlignment(Pos.CENTER_LEFT);
        return new Node[] {text, previews, message, actions, Ui.label(MediaRules.LIMITS, "media-limits")};
    }

    boolean hasDraft() {
        return !text.getText().isBlank() || !media.isEmpty();
    }

    void focusText() {
        text.requestFocus();
    }

    private void publish() {
        String written = text.getText();
        if (!hasDraft()) {
            message.error("Write something or attach media!");
            return;
        }
        List<Path> files = List.copyOf(media);
        message.clear();
        setDisable(true);
        if (!files.isEmpty()) {
            message.info("Sending…");
        }
        session.run(() -> publisher.publish(written, files), post -> {
            setDisable(false);
            message.clear();
            text.clear();
            media.clear();
            showPreviews();
            onPublished.accept(post);
        }, error -> {
            setDisable(false);
            message.error(error);
        });
    }

    private void chooseFiles() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Add media");
        List<String> all = new ArrayList<>(MediaRules.patterns(MediaRules.PHOTOS));
        all.addAll(MediaRules.patterns(MediaRules.VIDEOS));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Photos and videos", all));
        List<File> chosen = chooser.showOpenMultipleDialog(getScene().getWindow());
        if (chosen != null) {
            add(chosen);
        }
    }

    private void acceptDroppedFiles() {
        addEventFilter(javafx.scene.input.DragEvent.DRAG_OVER, event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
                event.consume();
            }
        });
        addEventFilter(javafx.scene.input.DragEvent.DRAG_DROPPED, event -> {
            if (event.getDragboard().hasFiles()) {
                add(event.getDragboard().getFiles());
                event.setDropCompleted(true);
                event.consume();
            }
        });
    }

    private void add(List<File> files) {
        List<Path> together = new ArrayList<>(media);
        files.stream().map(File::toPath).filter(file -> !together.contains(file)).forEach(together::add);
        String problem = MediaRules.problemWith(together);
        if (problem != null) {
            message.error(problem);
            return;
        }
        message.clear();
        media.clear();
        media.addAll(together);
        showPreviews();
    }

    private void showPreviews() {
        previews.getChildren().setAll(media.stream().map(this::preview).toList());
        Ui.show(previews, !media.isEmpty());
    }

    private Node preview(Path file) {
        StackPane preview = new StackPane();
        preview.getStyleClass().add("preview");
        preview.setMinSize(PREVIEW, PREVIEW);
        preview.setMaxSize(PREVIEW, PREVIEW);
        preview.getChildren().add(Ui.label(file.getFileName().toString()));
        if (!MediaRules.isVideo(file)) {
            CoverImage picture = new CoverImage();
            Rectangle corners = new Rectangle(PREVIEW, PREVIEW);
            corners.setArcWidth(20);
            corners.setArcHeight(20);
            picture.setClip(corners);
            // Read in the background; a format JavaFX cannot show keeps its name instead.
            Image image = new Image(file.toUri().toString(), 240, 240, true, true, true);
            image.progressProperty().addListener((property, before, now) -> {
                if (now.doubleValue() >= 1 && !image.isError() && !preview.getChildren().contains(picture)) {
                    picture.setImage(image);
                    preview.getChildren().add(1, picture);
                }
            });
        }
        Button remove = Ui.button("\u2715", "remove", () -> {
            media.remove(file);
            showPreviews();
        });
        remove.setAccessibleText("Remove " + file.getFileName());
        StackPane.setAlignment(remove, Pos.TOP_RIGHT);
        preview.getChildren().add(remove);
        return preview;
    }
}
