package com.socialpath.desktop.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** A screen before signing in: the header and a card with a form in the middle. */
class GuestPage extends BorderPane {

    GuestPage(double cardWidth, Node... content) {
        getStyleClass().add("page");
        Label brand = new Label("SocialPath");
        brand.getStyleClass().add("brand");
        HBox header = new HBox(brand);
        header.getStyleClass().add("page-header");
        setTop(header);

        VBox card = new VBox(content);
        card.getStyleClass().add("form-card");
        card.setAlignment(Pos.TOP_CENTER);
        card.setMaxSize(cardWidth, Region.USE_PREF_SIZE);
        StackPane middle = new StackPane(card);
        middle.getStyleClass().add("form-page");
        var scroll = Ui.scroll(middle);
        scroll.setFitToHeight(true);
        setCenter(scroll);
    }
}
