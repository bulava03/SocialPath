package com.socialpath.desktop.ui;

import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;

/** The line of a form that tells how it went; takes no room while there is nothing to tell. */
class FormMessage extends Label {

    private static final PseudoClass FAILED = PseudoClass.getPseudoClass("failed");

    FormMessage() {
        getStyleClass().add("form-message");
        setWrapText(true);
        setMinHeight(Region.USE_PREF_SIZE);
        setMaxWidth(Double.MAX_VALUE);
        clear();
    }

    void info(String text) {
        show(text, false);
    }

    void error(String text) {
        show(text, true);
    }

    void clear() {
        show("", false);
    }

    private void show(String text, boolean failed) {
        setText(text);
        pseudoClassStateChanged(FAILED, failed);
        Ui.show(this, !text.isEmpty());
    }
}
