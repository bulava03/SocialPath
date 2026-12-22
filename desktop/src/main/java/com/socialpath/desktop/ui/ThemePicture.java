package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Themes;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

/** A small page painted in a theme. */
class ThemePicture extends StackPane {

    private static final double WIDTH = 206;
    private static final double HEIGHT = 104;

    private final Backdrop backdrop = new Backdrop();
    private final Pane page = new Pane();

    ThemePicture() {
        setMinSize(WIDTH, HEIGHT);
        setMaxSize(WIDTH, HEIGHT);
        Rectangle corners = new Rectangle(WIDTH, HEIGHT);
        corners.setArcWidth(18);
        corners.setArcHeight(18);
        setClip(corners);
        getChildren().addAll(backdrop, page);
    }

    void show(Themes.Palette palette) {
        setStyle(ThemePainter.colors(palette.colors()));
        backdrop.show(palette, null);
        double round = Math.min(palette.radius(), 6);
        double pill = palette.radius() < 6 ? 2 : 6;
        page.getChildren().setAll(
                part("-sp-header-from", 7, 7, 192, 15, round), part("-sp-header-ink", 13, 12, 26, 5, 3),
                part("-sp-surface-strong", 7, 28, 55, 69, round), part("-sp-brand", 25, 36, 18, 18, 9),
                part("-sp-text", 18, 62, 33, 4, 2),
                part("-sp-surface-strong", 68, 28, 131, 69, round), part("-sp-text", 77, 38, 58, 5, 2),
                part("-sp-text-muted", 77, 50, 113, 4, 2), part("-sp-text-muted", 77, 60, 78, 4, 2),
                part("-sp-brand", 160, 77, 30, 11, pill));
    }

    private static Region part(String color, double x, double y, double width, double height, double radius) {
        Region part = new Region();
        part.setStyle("-fx-background-color:" + color + ";-fx-background-radius:" + radius + "px;");
        part.resizeRelocate(x, y, width, height);
        part.setPrefSize(width, height);
        part.setManaged(false);
        return part;
    }
}
