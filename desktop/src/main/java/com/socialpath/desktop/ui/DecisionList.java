package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Decision;
import com.socialpath.desktop.model.Decision.Appeal;
import com.socialpath.desktop.model.Decision.State;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

import java.util.List;

/** The administrators' decisions about the user, with a form for an appeal under each. */
final class DecisionList {

    private final Session session;
    private final Long appeal;
    private final Runnable onAppealed;

    private DecisionList(Session session, Long appeal, Runnable onAppealed) {
        this.session = session;
        this.appeal = appeal;
        this.onAppealed = onAppealed;
    }

    /**
     * Builds the list.
     * @param decisions the decisions
     * @param session sends appeals
     * @param appeal the decision whose form is open from the start, or null
     * @param permanentBlock whether the account is blocked for good, which closes all decisions but the block
     * @param onAppealed shows the list anew
     * @return the list
     */
    static VBox of(List<Decision> decisions, Session session, Long appeal, boolean permanentBlock,
                   Runnable onAppealed) {
        DecisionList list = new DecisionList(session, appeal, onAppealed);
        return EntryCard.list("Administrators' decisions", (permanentBlock
                ? "You can appeal against the block without an end. The other decisions are closed with it. "
                : "You can appeal against each of them, even if a block is over. ")
                + "Every time another administrator considers it. Once three have found a decision right, it is final.",
                "There are none.", decisions, list::card);
    }

    private EntryCard card(Decision decision) {
        EntryCard card = new EntryCard(Ui.label(decision.title(), "author"), decision.reason(), decision.madeAt());
        card.quote(decision.postText());
        if (decision.restorableUntil() != null) {
            card.text("It can be restored until " + Ui.date(decision.restorableUntil())
                    + ", if the decision turns out to be mistaken.");
        }
        List<Appeal> appeals = decision.appeals();
        for (int i = 0; i < appeals.size(); i++) {
            card.text("Your appeal: " + appeals.get(i).text());
            if (appeals.get(i).conclusion() != null) {
                boolean accepted = decision.state() == State.MISTAKEN && i == appeals.size() - 1;
                card.answer(accepted ? "The decision was mistaken." : "The decision was right.", appeals.get(i).conclusion());
            }
        }
        tellTheState(card, decision);
        return card;
    }

    private void tellTheState(EntryCard card, Decision decision) {
        switch (decision.state()) {
            case CONSIDERED -> card.answer("The appeal is being considered.", null);
            case FINAL -> card.text(decision.note());
            case MOOT -> card.answer(decision.appeals().isEmpty() ? "This cannot be appealed against any more."
                    : "The appeal is closed.", decision.note());
            case MISTAKEN -> {
                if (decision.note() != null) {
                    card.answer("The decision was mistaken.", decision.note());
                }
            }
            case APPEALABLE -> addForm(card, decision);
        }
    }

    private void addForm(EntryCard card, Decision decision) {
        TextArea text = new TextArea();
        text.setWrapText(true);
        text.setPrefRowCount(3);
        text.setMinHeight(100);
        FormMessage message = new FormMessage();
        VBox form = new VBox(8, Ui.label("Found right by " + decision.confirmed() + " of 3 administrators.", "form-hint"),
                Ui.fieldName("Why is the decision wrong?", text), text, message);
        form.getChildren().add(Ui.button("Send appeal", "primary", () -> {
            message.clear();
            form.setDisable(true);
            session.run(() -> session.moderation().appeal(decision.id(), text.getText()), onAppealed, error -> {
                form.setDisable(false);
                message.error(error);
            });
        }));
        Ui.show(form, false);
        Button open = Ui.button(decision.confirmed() == 1 ? "Appeal" : "Appeal once more", "soft", () -> { });
        open.setOnAction(event -> {
            Ui.show(open, false);
            Ui.show(form, true);
            text.requestFocus();
        });
        card.getChildren().addAll(open, form);
        if (Long.valueOf(decision.id()).equals(appeal)) {
            open.fire();
        }
    }
}
