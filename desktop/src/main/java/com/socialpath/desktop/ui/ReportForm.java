package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Option;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.BiConsumer;

/** The form for reporting a post, a comment or a user to the site's administrators. */
class ReportForm extends VBox {

    private static final List<Option> REASONS = List.of(
            new Option("SPAM", "Spam", null),
            new Option("ABUSE", "Insults or threats", null),
            new Option("INAPPROPRIATE", "Inappropriate content", null),
            new Option("IMPERSONATION", "Pretends to be someone else", null),
            new Option("OTHER", "Something else", null));

    private final Session session;
    private final BiConsumer<String, String> report;
    private final Runnable onSent;
    private final OptionBox reason = new OptionBox(null, REASONS);
    private final TextArea comment = new TextArea();
    private final FormMessage message = new FormMessage();

    /**
     * Creates the form.
     * @param session makes the request
     * @param report sends the reason's code and the comment
     * @param onSent runs when the report has been accepted
     */
    ReportForm(Session session, BiConsumer<String, String> report, Runnable onSent) {
        this.session = session;
        this.report = report;
        this.onSent = onSent;
        getStyleClass().add("report-form");
        setSpacing(8);
        comment.setPromptText("What is wrong? Optional.");
        comment.setAccessibleText("Comment");
        comment.setWrapText(true);
        comment.setPrefRowCount(2);
        comment.setMinHeight(74);
        HBox actions = new HBox(8, Ui.button("Cancel", "soft", () -> Ui.show(this, false)), Ui.spacer(),
                Ui.button("Send report", "primary", this::send));
        getChildren().addAll(Ui.fieldName("Reason", reason), reason, comment, message, actions,
                Ui.label("An administrator will look at it. Nobody else will know that you reported it. "
                        + "You can follow it in the menu, under My reports.",
                        "form-hint"));
    }

    private void send() {
        String code = reason.code();
        String words = comment.getText();
        message.clear();
        setDisable(true);
        session.run(() -> report.accept(code, words), () -> {
            Ui.show(this, false);
            onSent.run();
        }, error -> {
            setDisable(false);
            message.error(error);
        });
    }
}
