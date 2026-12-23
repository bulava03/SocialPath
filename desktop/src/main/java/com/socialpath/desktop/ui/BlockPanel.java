package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Block;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/** The block of the account: a clock for one with an end, a lock for one without. */
class BlockPanel extends HBox {

    private static final String CLOCK = "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20M12 6v6l4 2";
    private static final String LOCK = "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z"
            + "M7 11V7a5 5 0 0 1 10 0v4";

    BlockPanel(Block block) {
        super(16);
        getStyleClass().addAll("block-panel", block.permanent() ? "permanent" : "temporary");
        if (block.finalDecision()) {
            getStyleClass().add("final");
        }
        SVGPath icon = new SVGPath();
        icon.setContent(block.permanent() ? LOCK : CLOCK);
        icon.getStyleClass().add("block-icon");
        VBox words = new VBox(6, Ui.label(block.title(), "block-title"));
        if (block.reason() != null) {
            words.getChildren().add(Ui.label("Reason: " + block.reason(), "entry-state"));
        }
        words.getChildren().add(Ui.label(block.note()));
        if (block.finalDecision() && block.conclusion() != null) {
            words.getChildren().add(Ui.label(block.conclusion(), "entry-quote"));
        }
        words.setMinWidth(0);
        HBox.setHgrow(words, Priority.ALWAYS);
        getChildren().addAll(icon, words);
        setMinHeight(Region.USE_PREF_SIZE);
    }
}
