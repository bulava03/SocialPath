package com.socialpath.desktop.ui;

import javafx.beans.binding.Bindings;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** The first screen: a card with the server's address, in the look of the site's forms. */
public class ServerView extends BorderPane {

    private static final PseudoClass FAILED = PseudoClass.getPseudoClass("failed");

    public ServerView(ServerViewModel model) {
        getStyleClass().add("page");
        setTop(header());
        setCenter(new StackPane(card(model)));
    }

    private static HBox header() {
        Label brand = new Label("SocialPath");
        brand.getStyleClass().add("brand");
        HBox header = new HBox(brand);
        header.getStyleClass().add("page-header");
        return header;
    }

    private static VBox card(ServerViewModel model) {
        Label title = new Label("Connect to SocialPath");
        title.getStyleClass().add("form-title");
        Label subtitle = new Label("Enter the address you open the site at.");
        subtitle.getStyleClass().add("form-subtitle");

        TextField address = new TextField();
        address.textProperty().bindBidirectional(model.addressProperty());
        Label name = new Label("Server address");
        name.getStyleClass().add("field-name");
        name.setLabelFor(address);

        Label message = new Label();
        message.getStyleClass().add("form-message");
        message.setWrapText(true);
        message.setMaxWidth(Double.MAX_VALUE);
        message.textProperty().bind(model.messageProperty());
        message.visibleProperty().bind(message.textProperty().isNotEmpty());
        message.managedProperty().bind(message.visibleProperty());

        Button connect = new Button("Connect");
        connect.getStyleClass().add("primary");
        connect.setMaxWidth(Double.MAX_VALUE);
        connect.setDefaultButton(true);
        VBox.setMargin(connect, new Insets(8, 0, 0, 0));
        connect.setOnAction(event -> model.connect());

        var connecting = Bindings.equal(model.stateProperty(), ServerViewModel.State.CONNECTING);
        address.disableProperty().bind(connecting);
        connect.disableProperty().bind(connecting);
        model.stateProperty().addListener((property, before, now) ->
                message.pseudoClassStateChanged(FAILED, now == ServerViewModel.State.FAILED));

        VBox card = new VBox(title, subtitle, name, address, message, connect);
        card.getStyleClass().add("form-card");
        card.setAlignment(Pos.TOP_CENTER);
        card.setMaxSize(440, Region.USE_PREF_SIZE);
        name.setMaxWidth(Double.MAX_VALUE);
        return card;
    }
}
