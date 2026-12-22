package com.socialpath.desktop.ui;

import javafx.geometry.Orientation;
import javafx.scene.layout.Region;

/** A card on the left and the feed on the right; in a narrow window the card goes above the feed. */
class TwoColumns extends Region {

    private static final double GAP = 20;
    private static final double MIN_LEFT = 260;
    private static final double LEFT_PART = 0.22;
    private static final double NARROW = 780;

    private final Region left;
    private final Region right;

    TwoColumns(Region left, Region right) {
        this.left = left;
        this.right = right;
        getChildren().addAll(left, right);
        setMaxWidth(1680);
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computeMinWidth(double height) {
        return 0;
    }

    @Override
    protected double computePrefWidth(double height) {
        return 1680;
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected double computePrefHeight(double width) {
        if (width < 0) {
            return computePrefHeight(NARROW);
        }
        if (width < NARROW) {
            return left.prefHeight(width) + GAP + right.prefHeight(width);
        }
        double leftWidth = leftWidth(width);
        return Math.max(left.prefHeight(leftWidth), right.prefHeight(width - leftWidth - GAP));
    }

    @Override
    protected void layoutChildren() {
        double width = getWidth();
        if (width < NARROW) {
            double height = left.prefHeight(width);
            left.resizeRelocate(0, 0, width, height);
            right.resizeRelocate(0, height + GAP, width, right.prefHeight(width));
            return;
        }
        double leftWidth = leftWidth(width);
        double rightWidth = width - leftWidth - GAP;
        left.resizeRelocate(0, 0, leftWidth, left.prefHeight(leftWidth));
        right.resizeRelocate(leftWidth + GAP, 0, rightWidth, right.prefHeight(rightWidth));
    }

    private static double leftWidth(double width) {
        return Math.max(MIN_LEFT, Math.floor(width * LEFT_PART));
    }
}
