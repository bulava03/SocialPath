package com.socialpath.desktop.ui;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** The first screen: a card with the server's address, in the look of the site's forms. */
public class ServerView extends GuestPage {

    public ServerView(ServerViewModel model) {
        super(440, content(model));
    }

    private static Node[] content(ServerViewModel model) {
        TextField address = new TextField();
        address.textProperty().bindBidirectional(model.addressProperty());
        Label name = Ui.fieldName("Server address", address);
        name.setMaxWidth(Double.MAX_VALUE);

        FormMessage message = new FormMessage();
        model.stateProperty().addListener((property, before, now) -> {
            if (now == ServerViewModel.State.FAILED) {
                message.error(model.messageProperty().get());
            } else {
                message.info(model.messageProperty().get());
            }
        });

        Button connect = Ui.wideButton("Connect", "primary", model::connect);
        connect.setDefaultButton(true);
        VBox.setMargin(connect, new Insets(8, 0, 0, 0));

        var connecting = Bindings.equal(model.stateProperty(), ServerViewModel.State.CONNECTING);
        address.disableProperty().bind(connecting);
        connect.disableProperty().bind(connecting);

        return new Node[] {Ui.label("Connect to SocialPath", "form-title"),
            Ui.label("Enter the address you open the site at.", "form-subtitle"), name, address, message, connect};
    }
}
