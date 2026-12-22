package com.socialpath.desktop.ui;

import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/** Searches for people and groups. */
class SearchBar extends HBox {

    private final TextField text = Ui.field("Search...");

    SearchBar(Navigator navigator) {
        getStyleClass().add("search-bar");
        HBox.setHgrow(text, Priority.ALWAYS);
        Runnable search = () -> {
            if (!text.getText().isBlank()) {
                navigator.openSearch(text.getText().strip());
            }
        };
        text.setOnAction(event -> search.run());
        getChildren().addAll(text, Ui.button("Search", "primary", search));
    }

    void setText(String shown) {
        text.setText(shown);
    }
}
