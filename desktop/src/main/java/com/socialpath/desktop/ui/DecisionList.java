package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ModerationApi;
import com.socialpath.desktop.model.Decision;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/** The administrators' decisions about the user, with a form for an appeal under each. */
final class DecisionList {

    private final ModerationApi api;
    private final Requests requests;
    private final Runnable onAppealed;

    /** Makes a request in the background. */
    @FunctionalInterface
    interface Requests {

        void run(Runnable request, Runnable onSuccess, Consumer<String> onError);
    }

    private DecisionList(ModerationApi api, Requests requests, Runnable onAppealed) {
        this.api = api;
        this.requests = requests;
        this.onAppealed = onAppealed;
    }

    /**
     * Builds the list.
     * @param decisions the decisions
     * @param api sends appeals
     * @param requests runs them
     * @param onAppealed shows the list anew
     * @return the list
     */
    static VBox of(List<Decision> decisions, ModerationApi api, Requests requests, Runnable onAppealed) {
        DecisionList list = new DecisionList(api, requests, onAppealed);
        return EntryCard.list("Administrators' decisions", "You can appeal against each of them once, even if a block "
                + "is over. Another administrator will consider it.", "There are none.", decisions, list::card);
    }

    private EntryCard card(Decision decision) {
        EntryCard card = new EntryCard(Ui.label(decision.title(), "author"), decision.reason(), decision.madeAt());
        card.quote(decision.postText());
        if (decision.restorableUntil() != null) {
            card.text("It can be restored until " + Ui.date(decision.restorableUntil())
                    + ", if the decision turns out to be mistaken.");
        }
        if (decision.appeal() != null) {
            card.text("Your appeal: " + decision.appeal());
        }
        tellTheAnswer(card, decision);
        if (decision.canBeAppealed()) {
            addForm(card, decision);
        }
        return card;
    }

    private static void tellTheAnswer(EntryCard card, Decision decision) {
        if (decision.conclusion() != null) {
            card.answer(decision.mistaken() ? "The decision was mistaken." : "The decision was right.",
                    decision.conclusion());
        } else if (decision.moot()) {
            card.answer(decision.appeal() == null ? "This cannot be appealed against any more." : "The appeal is closed.",
                    "The post or comment yours was under has been deleted, so there is nothing to restore.");
        } else if (decision.appeal() != null) {
            card.answer("The appeal is being considered.", null);
        }
    }

    private void addForm(EntryCard card, Decision decision) {
        TextArea text = new TextArea();
        text.setWrapText(true);
        text.setPrefRowCount(3);
        text.setMinHeight(100);
        FormMessage message = new FormMessage();
        VBox form = new VBox(8, Ui.fieldName("Why is the decision wrong?", text), text, message);
        form.getChildren().add(Ui.button("Send appeal", "primary", () -> {
            message.clear();
            form.setDisable(true);
            requests.run(() -> api.appeal(decision.id(), text.getText()), onAppealed, error -> {
                form.setDisable(false);
                message.error(error);
            });
        }));
        Ui.show(form, false);
        Button open = Ui.button("Appeal", "soft", () -> { });
        open.setOnAction(event -> {
            Ui.show(open, false);
            Ui.show(form, true);
            text.requestFocus();
        });
        card.getChildren().addAll(open, form);
    }
}
