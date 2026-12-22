package com.socialpath.desktop.ui;

import com.socialpath.desktop.SocialPathApp;
import com.socialpath.desktop.model.Themes;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.Objects;

/** What is behind all panels: a color, over it a picture, over that a shade. */
class Backdrop extends StackPane {

    private static final Image PICTURE = new Image(
            Objects.requireNonNull(SocialPathApp.class.getResourceAsStream("background.jpg")));

    private final Region picture = new Region();

    Backdrop() {
        getStyleClass().add("backdrop");
        Region shade = new Region();
        shade.getStyleClass().add("backdrop-shade");
        // The picture is recolored once, not on every change in front of it.
        picture.setCache(true);
        setMouseTransparent(true);
        getChildren().addAll(picture, shade);
        show(null, null);
    }

    /**
     * Shows the background of a theme.
     * @param palette the theme, or null for Classic
     * @param photo the user's photo, or null for the program's picture
     */
    void show(Themes.Palette palette, Image photo) {
        if (palette != null && !palette.picture()) {
            picture.setBackground(null);
            return;
        }
        picture.setBackground(cover(photo == null ? PICTURE : photo));
        picture.setEffect(photo != null || palette == null || palette.hue() == 0 && palette.saturation() == 1 ? null
                : new ColorAdjust(palette.hue() / 180.0, palette.saturation() - 1, 0, 0));
    }

    private static Background cover(Image image) {
        return new Background(new BackgroundImage(image, BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT,
                BackgroundPosition.CENTER, new BackgroundSize(BackgroundSize.AUTO, BackgroundSize.AUTO, false, false,
                false, true)));
    }
}
