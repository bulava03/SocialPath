package com.socialpath.desktop.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.function.BiConsumer;

/** The card beside a feed: the picture, the name, facts and buttons. */
class SideCard extends VBox {

    private static final double PICTURE = 160;

    private final VBox facts = new VBox();
    private final VBox buttons = new VBox(8);
    private final FormMessage message = new FormMessage();
    private final Session session;

    SideCard(Session session, String imageId, String name, Node... underName) {
        this.session = session;
        getStyleClass().addAll("surface", "side-card");
        Label title = Ui.label(name, "side-title");
        title.setTextAlignment(TextAlignment.CENTER);
        title.setAlignment(Pos.CENTER);
        facts.getStyleClass().add("side-facts");
        getChildren().addAll(new Avatar(PICTURE, imageId, session.images()), title);
        getChildren().addAll(underName);
        getChildren().addAll(facts, buttons, message);
        setMinWidth(0);
    }

    void fact(String name, String value) {
        if (!Ui.isBlank(value)) {
            fact(name, Ui.label(value, "fact-value"));
        }
    }

    void fact(String name, Node... value) {
        VBox fact = new VBox(1, Ui.label(name.toUpperCase(java.util.Locale.ROOT), "fact-name"));
        fact.getChildren().addAll(value);
        facts.getChildren().add(fact);
    }

    void button(String text, String style, Runnable action) {
        buttons.getChildren().add(Ui.wideButton(text, style, action));
    }

    /**
     * Adds the button that opens the form for reporting whoever the card is about.
     * @param report sends the reason's code and the comment
     */
    void report(BiConsumer<String, String> report) {
        Button open = Ui.wideButton("Report user", "quiet", () -> { });
        ReportForm form = new ReportForm(session, report, () -> {
            open.setText("Reported");
            open.setDisable(true);
        });
        Ui.show(form, false);
        open.setOnAction(event -> Ui.show(form, !form.isVisible()));
        buttons.getChildren().addAll(open, form);
    }

    /**
     * Adds a button that makes a request.
     * @param text the button's text
     * @param style its look
     * @param request the request
     * @param onDone runs after it
     */
    void request(String text, String style, Runnable request, Runnable onDone) {
        button(text, style, () -> {
            message.clear();
            buttons.setDisable(true);
            session.run(request, onDone, error -> {
                buttons.setDisable(false);
                message.error(error);
            });
        });
    }
}
