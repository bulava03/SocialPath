package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.StoreException;
import javafx.scene.control.Label;

/** A line that says how something went; takes no room while there is nothing to say. */
class Message extends Label {

    Message() {
        getStyleClass().add("message");
        setWrapText(true);
        setMinHeight(USE_PREF_SIZE);
        setMaxWidth(Double.MAX_VALUE);
        visibleProperty().bind(textProperty().isNotEmpty());
        managedProperty().bind(visibleProperty());
    }

    void info(String text) {
        getStyleClass().remove("failed");
        setText(text);
    }

    void error(String text) {
        if (!getStyleClass().contains("failed")) {
            getStyleClass().add("failed");
        }
        setText(text);
    }

    void error(Exception error) {
        if (!(error instanceof StoreException)) {
            System.getLogger(Message.class.getName()).log(System.Logger.Level.ERROR, "Unexpected error", error);
        }
        error(error instanceof StoreException ? error.getMessage() : "Something went wrong. Please try again.");
    }
}
