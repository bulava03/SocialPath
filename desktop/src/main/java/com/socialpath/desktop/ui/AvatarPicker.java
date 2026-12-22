package com.socialpath.desktop.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;

/** Changes or removes the picture of a profile or a group; takes effect when the form is saved. */
class AvatarPicker extends VBox {

    private static final double SIZE = 140;

    private final Avatar avatar = new Avatar(SIZE);
    private final Label note = Ui.label(
            "Preview is not available for this file. It will be checked and converted when you save.", "form-hint");
    private Path chosen;
    private boolean removed;

    AvatarPicker(String imageId, Images images) {
        super(10);
        setAlignment(Pos.CENTER);
        avatar.show(imageId, images);
        HBox buttons = new HBox(8, Ui.button("Change photo", "soft", this::choose),
                Ui.button("Remove", "undo", this::remove));
        buttons.setAlignment(Pos.CENTER);
        Ui.show(note, false);
        getChildren().addAll(avatar, buttons, note);
    }

    Path chosen() {
        return chosen;
    }

    boolean isRemoved() {
        return removed;
    }

    private void choose() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Change photo");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Photos",
                MediaRules.patterns(MediaRules.AVATARS)));
        File file = chooser.showOpenDialog(getScene().getWindow());
        if (file != null) {
            use(file);
        }
    }

    void use(File file) {
        chosen = file.toPath();
        removed = false;
        Image image = new Image(file.toURI().toString(), SIZE * 2, SIZE * 2, true, true, false);
        avatar.show(image.isError() ? null : image);
        Ui.show(note, image.isError());
    }

    private void remove() {
        chosen = null;
        removed = true;
        avatar.show(null);
        Ui.show(note, false);
    }
}
