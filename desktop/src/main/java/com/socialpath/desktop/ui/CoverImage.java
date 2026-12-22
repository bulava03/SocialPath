package com.socialpath.desktop.ui;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;

/** A picture that fills whatever room it is given: scaled to cover it, the middle shown, the rest cut off. */
class CoverImage extends Region {

    private final ImageView view = new ImageView();

    CoverImage() {
        getStyleClass().add("cover");
        view.setSmooth(true);
        getChildren().add(view);
    }

    Image getImage() {
        return view.getImage();
    }

    final void setImage(Image image) {
        view.setImage(image);
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        Image image = view.getImage();
        double width = getWidth();
        double height = getHeight();
        if (image == null || image.getWidth() <= 0 || width <= 0 || height <= 0) {
            return;
        }
        view.setViewport(middle(image.getWidth(), image.getHeight(), width / height));
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.relocate(0, 0);
    }

    /**
     * The largest middle part of a picture with the wanted proportions.
     * @param width the picture's width
     * @param height the picture's height
     * @param ratio the wanted width to height
     * @return the part
     */
    static Rectangle2D middle(double width, double height, double ratio) {
        double partWidth = Math.min(width, height * ratio);
        double partHeight = Math.min(height, width / ratio);
        return new Rectangle2D((width - partWidth) / 2, (height - partHeight) / 2, partWidth, partHeight);
    }
}
