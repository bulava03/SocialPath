package com.socialpath.desktop.ui;

import javafx.scene.Node;
import javafx.scene.layout.VBox;

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

/** A report or a decision in a list. */
class EntryCard extends VBox {

    static final double WIDTH = 640;

    EntryCard(Node title, String reason, Instant at) {
        super(8);
        getStyleClass().add("entry");
        getChildren().addAll(title, Ui.label(reason == null ? Ui.dateTime(at) : reason + " · " + Ui.dateTime(at),
                "form-hint"));
    }

    void quote(String text) {
        if (!Ui.isBlank(text)) {
            getChildren().add(Ui.label(text, "entry-quote"));
        }
    }

    void text(String text) {
        getChildren().add(Ui.label(text));
    }

    /**
     * Tells how it stands or ended.
     * @param state in a few words
     * @param more an explanation, or null
     */
    void answer(String state, String more) {
        VBox answer = new VBox(2, Ui.label(state, "entry-state"));
        answer.getStyleClass().add("entry-answer");
        if (more != null) {
            answer.getChildren().add(Ui.label(more));
        }
        getChildren().add(answer);
    }

    /**
     * A list of cards under a title.
     * @param title the title
     * @param subtitle what the list is
     * @param empty what to say when there is nothing
     * @param items what the cards are about
     * @param card makes a card
     * @param <T> the type of the items
     * @return the list
     */
    static <T> VBox list(String title, String subtitle, String empty, List<T> items, Function<T, EntryCard> card) {
        VBox list = new VBox(12, Ui.label(title, "form-title"), Ui.label(items.isEmpty() ? empty : subtitle,
                "form-subtitle"));
        list.getChildren().addAll(items.stream().map(card).toList());
        list.setMaxWidth(WIDTH);
        return list;
    }

    /**
     * The same list as a page of its own.
     * @param list the list
     * @return the list on a panel
     */
    static VBox onPanel(VBox list) {
        list.getStyleClass().add("form-card");
        return list;
    }
}
