package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Themes;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/** The themes: a chosen one is saved and shown at once; the user's own one has a form under them. */
class AppearanceView extends VBox {

    private final Session session;
    private final FormMessage message = new FormMessage();
    private final CheckBox device = new CheckBox("Same as my device");
    private final FlowPane list = new FlowPane(14, 14);
    private final VBox own = new VBox();

    AppearanceView(Session session, Themes themes) {
        super(16);
        this.session = session;
        device.setOnAction(event -> choose(null, device.isSelected()));
        VBox deviceRow = new VBox(device, Ui.label("Classic when it is light, Dark when it is dark.", "form-hint"));
        deviceRow.getStyleClass().add("theme-device");
        list.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(message, deviceRow, list, own);
        // Colors that were tried but not saved go with the page.
        sceneProperty().addListener((property, before, now) -> {
            if (now == null) {
                session.themes().restore();
            }
        });
        show(themes);
    }

    private void show(Themes themes) {
        device.setSelected(themes.followDevice());
        list.getChildren().clear();
        own.getChildren().clear();
        for (Themes.Choice each : themes.themes()) {
            boolean chosen = !themes.followDevice() && each.id().equals(themes.theme());
            ThemePicture picture = new ThemePicture();
            picture.show(each.palette());
            Button button = Ui.button(each.label(), "theme-choice", () -> choose(each.id(), false));
            button.setGraphic(picture);
            button.setContentDisplay(ContentDisplay.TOP);
            button.setGraphicTextGap(8);
            button.setAccessibleText(each.label() + (chosen ? ", chosen" : ""));
            if (chosen) {
                button.getStyleClass().add("chosen");
            }
            list.getChildren().add(button);
            if (chosen && Themes.CUSTOM.equals(each.id())) {
                own.getChildren().add(new OwnThemeForm(session, themes.custom(), picture, message, this::showSaved));
            }
        }
    }

    private void showSaved(Themes themes) {
        session.themes().show(themes);
        show(themes);
        message.info("Your theme has been saved.");
    }

    private void choose(String theme, boolean followDevice) {
        message.clear();
        setDisable(true);
        session.run(() -> session.theme().choose(theme, followDevice), themes -> {
            setDisable(false);
            session.themes().show(themes);
            show(themes);
        }, error -> {
            setDisable(false);
            device.setSelected(session.themes().themes().followDevice());
            message.error(error);
        });
    }
}
