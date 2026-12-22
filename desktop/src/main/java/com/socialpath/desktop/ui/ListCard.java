package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.GroupSummary;
import com.socialpath.desktop.model.Person;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.stream.Stream;

/** A person or a group in a list. The card opens its page; buttons below do the rest. */
class ListCard extends VBox {

    private final FormMessage message = new FormMessage();
    private final HBox actions = new HBox();

    private ListCard(Session session, String name, String imageId, Runnable open, Stream<String> facts) {
        getStyleClass().addAll("surface", "list-card");
        VBox text = new VBox(3, Ui.label(name, "list-name"));
        facts.filter(fact -> !Ui.isBlank(fact)).forEach(fact -> text.getChildren().add(Ui.label(fact, "list-meta")));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        actions.getStyleClass().add("list-actions");
        Ui.show(actions, false);
        getChildren().addAll(new HBox(14, new Avatar(64, imageId, session.images()), text), message, actions);
        setAccessibleText(name);
        setFocusTraversable(true);
        setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                open.run();
            }
        });
        setOnKeyPressed(event -> {
            if (event.getTarget() == this && event.getCode() == KeyCode.ENTER) {
                open.run();
            }
        });
    }

    static ListCard of(Person person, Session session, Navigator navigator) {
        return new ListCard(session, person.fullName(), person.imageId(), () -> navigator.openUser(person.login()),
                Stream.of(person.workplace(), person.education(), person.place()));
    }

    static ListCard of(GroupSummary group, Session session, Navigator navigator) {
        return new ListCard(session, group.name(), group.imageId(), () -> navigator.openGroup(group.id()),
                Stream.of(group.about()));
    }

    void addAction(String text, String style, Runnable action) {
        Button button = Ui.wideButton(text, style, action);
        HBox.setHgrow(button, Priority.ALWAYS);
        button.setPrefWidth(120);
        actions.getChildren().add(button);
        Ui.show(actions, true);
    }

    void showError(String text) {
        message.error(text);
    }

    /**
     * Puts cards into a grid, or a note when there are none.
     * @param cards the cards
     * @param whenEmpty the note
     * @return the grid or the note
     */
    static Node grid(java.util.List<ListCard> cards, String whenEmpty) {
        if (!cards.isEmpty()) {
            return new CardGrid(cards);
        }
        VBox note = new VBox(Ui.label(whenEmpty, "muted"));
        note.getStyleClass().add("empty-note");
        return note;
    }
}
