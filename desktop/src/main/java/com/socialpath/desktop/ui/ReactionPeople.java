package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.ReactionKind;
import com.socialpath.desktop.model.Reactions.People;
import com.socialpath.desktop.model.Reactions.Person;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Who has reacted to a post or comment, under it. */
class ReactionPeople extends VBox {

    private static final double AVATAR = 30;
    private static final double ICON = 18;

    private final FeedContext feed;
    private final long post;
    private final VBox shown = new VBox(6);
    private final FormMessage message = new FormMessage();

    ReactionPeople(FeedContext feed, long post) {
        super(8);
        this.feed = feed;
        this.post = post;
        getStyleClass().add("report-form");
        getChildren().addAll(Ui.label("Reactions", "field-name"), shown, message,
                Ui.button("Close", "soft", () -> Ui.show(this, false)));
        load(null);
    }

    /** Asks anew: somebody may have reacted meanwhile. */
    final void reload() {
        load(null);
    }

    private void load(Long before) {
        message.clear();
        feed.session().run(() -> feed.session().posts().reactions(post, before), portion -> {
            if (before == null) {
                shown.getChildren().clear();
            }
            append(portion);
        }, message::error);
    }

    private void append(People portion) {
        portion.people().forEach(person -> shown.getChildren().add(line(person)));
        if (shown.getChildren().isEmpty()) {
            shown.getChildren().add(Ui.label("Nobody any more.", "form-hint"));
        }
        if (portion.nextBefore() != null) {
            Button more = Ui.button("Show more", "quiet", () -> { });
            more.getStyleClass().add("replies-more");
            more.setOnAction(event -> {
                shown.getChildren().remove(more);
                load(portion.nextBefore());
            });
            shown.getChildren().add(more);
        }
    }

    private Node line(Person person) {
        HBox line = new HBox(10, new Avatar(AVATAR, person.imageId(), feed.session().images()),
                Ui.link(person.name(), () -> feed.navigator().openUser(person.login())), Ui.spacer(),
                kind(person.kind()));
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }

    private static Node kind(ReactionKind kind) {
        Node icon = ReactionsBar.icon(kind, ICON);
        icon.getStyleClass().add("reaction-of-person");
        icon.setAccessibleText(kind.label());
        Tooltip.install(icon, new Tooltip(kind.label()));
        return icon;
    }
}
