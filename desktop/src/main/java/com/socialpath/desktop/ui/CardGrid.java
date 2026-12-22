package com.socialpath.desktop.ui;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.util.List;

/** Cards in as many equal columns as fit. The cards of one row are equally high. */
class CardGrid extends Region {

    private static final double GAP = 14;
    private static final double MIN_CARD = 300;

    CardGrid(List<? extends Node> cards) {
        getChildren().addAll(cards);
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
        return 3 * MIN_CARD + 2 * GAP;
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected double computePrefHeight(double width) {
        return place(width < 0 ? computePrefWidth(-1) : width, false);
    }

    @Override
    protected void layoutChildren() {
        place(getWidth(), true);
    }

    private double place(double width, boolean move) {
        List<Node> cards = getManagedChildren();
        int columns = columns(width);
        double cardWidth = (width - (columns - 1) * GAP) / columns;
        double top = 0;
        for (int start = 0; start < cards.size(); start += columns) {
            List<Node> row = cards.subList(start, Math.min(start + columns, cards.size()));
            double height = row.stream().mapToDouble(card -> card.prefHeight(cardWidth)).max().orElse(0);
            if (move) {
                for (int i = 0; i < row.size(); i++) {
                    row.get(i).resizeRelocate(i * (cardWidth + GAP), top, cardWidth, height);
                }
            }
            top += height + GAP;
        }
        return Math.max(0, top - GAP);
    }

    static int columns(double width) {
        return Math.max(1, (int) ((width + GAP) / (MIN_CARD + GAP)));
    }
}
