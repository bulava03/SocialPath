package com.socialpath.desktop.ui;

import com.socialpath.desktop.SocialPathApp;
import com.socialpath.desktop.model.UserSummary;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;

import java.util.Objects;

/** A round picture of a person or a group, or the site's placeholder. */
class Avatar extends StackPane {

    private static final Image PLACEHOLDER = new Image(Objects.requireNonNull(
            SocialPathApp.class.getResourceAsStream("photo.png")));

    private final CoverImage picture = new CoverImage();
    private String shownId;
    /** Kept here, as nothing else holds it. */
    private ChangeListener<UserSummary> ownPicture;

    Avatar(double size) {
        getStyleClass().add("avatar");
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        picture.setImage(PLACEHOLDER);
        picture.setClip(new Circle(size / 2, size / 2, size / 2));
        getChildren().add(picture);
    }

    Avatar(double size, String imageId, Images images) {
        this(size);
        show(imageId, images);
    }

    /**
     * Shows a picture from the server.
     * @param imageId its file id, or null for the placeholder
     * @param images loads it
     */
    final void show(String imageId, Images images) {
        shownId = imageId;
        picture.setImage(PLACEHOLDER);
        if (imageId != null) {
            boolean thumbnail = getPrefWidth() <= 100;
            images.load(imageId, thumbnail, image -> {
                // Another picture may have been chosen meanwhile.
                if (imageId.equals(shownId)) {
                    picture.setImage(image);
                }
            });
        }
    }

    /**
     * Shows the user's own picture, also after they change it.
     * @param user the signed-in user
     * @param images loads the picture
     */
    void follow(ObservableValue<UserSummary> user, Images images) {
        show(user.getValue().imageId(), images);
        ownPicture = (property, before, now) -> show(now.imageId(), images);
        // Weak: the user outlives the pages, which must not be kept in memory by this.
        user.addListener(new WeakChangeListener<>(ownPicture));
    }

    void show(Image image) {
        shownId = null;
        picture.setImage(image == null ? PLACEHOLDER : image);
    }
}
