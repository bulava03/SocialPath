package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.OneTimeCode;
import javafx.geometry.Pos;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** A one-time code to be passed on to the administrator. */
class CodeView extends VBox {

    CodeView(OneTimeCode code) {
        super(6);
        HBox line = new HBox(14, Ui.label(code.text(), "code"), Ui.button("Copy", "soft", () -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(code.text());
            Clipboard.getSystemClipboard().setContent(content);
        }));
        line.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(line, Ui.label("Pass this code on: with it they choose a password on the admin server. "
                + "It works once, for 24 hours, and will not be shown again.", "muted"));
    }
}
