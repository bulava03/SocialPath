package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.Person;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Arrays;

/** A person with what can be done about them; each thing is asked about once more before it is done. */
class PersonRow extends HBox {

    private final HBox actions = new HBox(8);

    /**
     * Something to do about the person.
     * @param text the button's text
     * @param style its look
     * @param question asked after a click on it
     * @param onConfirmed does it
     */
    record Action(String text, String style, String question, Runnable onConfirmed) {
    }

    /**
     * Creates the row.
     * @param person who
     * @param note more about them, may be empty
     * @param possible what can be done
     */
    PersonRow(Person person, String note, Action... possible) {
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
        offer(possible);
    }

    private void offer(Action... possible) {
        actions.getChildren().setAll(Arrays.stream(possible)
                .map(action -> Ui.button(action.text(), action.style(), () -> ask(action, possible)))
                .toArray(Button[]::new));
    }

    private void ask(Action action, Action... possible) {
        actions.getChildren().setAll(Ui.label(action.question(), "question"),
                Ui.button("Yes", action.style(), action.onConfirmed()),
                Ui.button("Cancel", "soft", () -> offer(possible)));
    }
}
