package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.Person;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** A person with one thing to do about them, which is asked about once more before it is done. */
class PersonRow extends HBox {

    private final HBox actions = new HBox(8);

    /**
     * Creates the row.
     * @param person who
     * @param note more about them, may be empty
     * @param action the button's text
     * @param style its look
     * @param question asked after a click on it
     * @param onConfirmed does it
     */
    PersonRow(Person person, String note, String action, String style, String question, Runnable onConfirmed) {
        super(12);
        getStyleClass().addAll("panel", "person");
        setAlignment(Pos.CENTER_LEFT);
        setAccessibleText(person.login());
        VBox who = new VBox(2, Ui.label(person.name(), "name"),
                Ui.label(note.isEmpty() ? person.login() : person.login() + " · " + note, "muted"));
        who.setMinWidth(0);
        HBox.setHgrow(who, Priority.ALWAYS);
        actions.setAlignment(Pos.CENTER_RIGHT);
        getChildren().addAll(who, actions);
        ask(action, style, question, onConfirmed);
    }

    private void ask(String action, String style, String question, Runnable onConfirmed) {
        actions.getChildren().setAll(Ui.button(action, style, () -> actions.getChildren().setAll(
                Ui.label(question, "question"),
                Ui.button("Yes", style, onConfirmed),
                Ui.button("Cancel", "soft", () -> ask(action, style, question, onConfirmed)))));
    }
}
