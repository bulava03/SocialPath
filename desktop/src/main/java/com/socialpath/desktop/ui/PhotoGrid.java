package com.socialpath.desktop.ui;

import javafx.geometry.Orientation;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;

import java.util.List;

/**
 * The photos of a post, laid out as on the site: one is shown whole, two and
 * four in pairs of squares, three and five with a wide one on top.
 */
class PhotoGrid extends Region {

    private static final double GAP = 4;
    private static final double MAX_HEIGHT = 460;
    private static final double LOADING_HEIGHT = 240;
    private static final double WIDE = 16.0 / 9;
    private static final double CORNERS = 24;

    private final List<CoverImage> tiles;
    private final Rectangle clip = new Rectangle();

    PhotoGrid(List<String> ids, Images images) {
        tiles = ids.stream().map(id -> tile(id, images)).toList();
        getChildren().addAll(tiles);
        clip.setArcWidth(CORNERS);
        clip.setArcHeight(CORNERS);
        setClip(clip);
        setMinWidth(0);
    }

    private CoverImage tile(String id, Images images) {
        CoverImage tile = new CoverImage();
        images.load(id, false, image -> {
            tile.setImage(image);
            // The size of a single photo is known only now.
            requestLayout();
        });
        return tile;
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computePrefWidth(double height) {
        return 600;
    }

    @Override
    protected double computePrefHeight(double width) {
        if (tiles.size() == 1) {
            return single(width)[1];
        }
        double square = (width - GAP) / 2;
        boolean wideFirst = tiles.size() % 2 == 1;
        int rows = tiles.size() / 2;
        return (wideFirst ? width / WIDE + GAP : 0) + rows * square + (rows - 1) * GAP;
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        double width = getWidth();
        if (tiles.size() == 1) {
            double[] size = single(width);
            tiles.getFirst().resizeRelocate(0, 0, size[0], size[1]);
            clip.setWidth(size[0]);
            clip.setHeight(size[1]);
            return;
        }
        clip.setWidth(width);
        clip.setHeight(getHeight());
        double square = (width - GAP) / 2;
        double top = 0;
        int index = 0;
        if (tiles.size() % 2 == 1) {
            tiles.getFirst().resizeRelocate(0, 0, width, width / WIDE);
            top = width / WIDE + GAP;
            index = 1;
        }
        for (int column = 0; index < tiles.size(); index++, column = 1 - column) {
            tiles.get(index).resizeRelocate(column * (square + GAP), top, square, square);
            top += column * (square + GAP);
        }
    }

    private double[] single(double width) {
        Image image = tiles.getFirst().getImage();
        return image == null ? new double[] {Math.min(width, LOADING_HEIGHT * WIDE), LOADING_HEIGHT}
                : fit(image.getWidth(), image.getHeight(), width, MAX_HEIGHT);
    }

    /**
     * Shrinks a photo to the room there is; a small one is not enlarged.
     * @param width its width
     * @param height its height
     * @param maxWidth the widest it may be
     * @param maxHeight the highest it may be
     * @return the width and height to show
     */
    static double[] fit(double width, double height, double maxWidth, double maxHeight) {
        double scale = Math.min(1, Math.min(maxWidth / width, maxHeight / height));
        return new double[] {width * scale, height * scale};
    }
}
