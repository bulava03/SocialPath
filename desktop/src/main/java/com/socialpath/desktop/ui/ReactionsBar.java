package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.ReactionKind;
import com.socialpath.desktop.model.Reactions;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The reactions to a post or comment. The button likes at once, or takes the
 * reaction back; the other kinds open above it under the pointer or with the
 * Up key.
 */
class ReactionsBar extends HBox {

    /** Line icons (Feather, MIT, but the laugh), the same as on the site. */
    private static final Map<ReactionKind, String> SHAPES = Map.of(
            ReactionKind.LIKE, "M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01z",
            ReactionKind.LOVE, "M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 "
                    + "0 0 0-7.78 7.78L12 21.23l8.84-8.84a5.5 5.5 0 0 0 0-7.78z",
            ReactionKind.LAUGH, "M2 8.5L5.5 4.5l3.5 4M15 8.5l3.5-4 3.5 4M2.5 13h19a9.5 8.5 0 0 1-19 0z",
            ReactionKind.WOW, "M13 2L3 14h9l-1 8 10-12h-9z",
            ReactionKind.SAD, "M16 13v7M8 13v7M12 15v7M20 16.58A5 5 0 0 0 18 7h-1.26A8 8 0 1 0 4 15.25");
    private static final double GRID = 24;
    private static final double SMALL = 15;
    private static final double LARGE = 20;

    private final Session session;
    private final long post;
    private final Runnable onPeople;
    private final Consumer<String> onError;
    private final ContextMenu choice = new ContextMenu();
    private final PauseTransition opening = new PauseTransition(Duration.millis(300));

    /**
     * Creates the bar.
     * @param session makes the requests
     * @param post the post or comment
     * @param reactions the reactions to it
     * @param onPeople shows or hides who has reacted
     * @param onError tells what went wrong; null when nothing has
     */
    ReactionsBar(Session session, long post, Reactions reactions, Runnable onPeople, Consumer<String> onError) {
        this.session = session;
        this.post = post;
        this.onPeople = onPeople;
        this.onError = onError;
        setAlignment(Pos.CENTER_LEFT);
        choice.getStyleClass().add("reaction-choice");
        show(reactions);
    }

    /**
     * A reaction's icon, drawn in the colors of the theme.
     * @param kind the reaction
     * @param size how large
     * @return the icon
     */
    static Node icon(ReactionKind kind, double size) {
        SVGPath shape = new SVGPath();
        shape.setContent(SHAPES.get(kind));
        shape.getStyleClass().add("reaction-icon");
        shape.getTransforms().add(new Scale(size / GRID, size / GRID));
        Pane icon = new Pane(shape);
        icon.setMinSize(size, size);
        icon.setPrefSize(size, size);
        icon.setMaxSize(size, size);
        return icon;
    }

    private void show(Reactions reactions) {
        getChildren().clear();
        if (reactions.open()) {
            getChildren().add(own(reactions.mine()));
        }
        if (reactions.total() > 0) {
            getChildren().add(total(reactions));
        }
    }

    private Button own(ReactionKind mine) {
        Button button = Ui.button(mine == null ? "Like" : mine.label(), "quiet",
                () -> react(mine == null ? ReactionKind.LIKE : null));
        button.getStyleClass().add("react");
        if (mine != null) {
            button.getStyleClass().add("chosen");
        }
        button.setGraphic(icon(mine == null ? ReactionKind.LIKE : mine, SMALL));
        HBox kinds = new HBox(2);
        Arrays.stream(ReactionKind.values()).forEach(kind -> kinds.getChildren().add(choose(kind, mine)));
        CustomMenuItem item = new CustomMenuItem(kinds, false);
        item.getStyleClass().add("reaction-choice-item");
        choice.getItems().setAll(item);
        kinds.setOnMouseExited(event -> choice.hide());
        opening.setOnFinished(event -> open(button));
        button.setOnMouseEntered(event -> opening.playFromStart());
        button.setOnMouseExited(event -> opening.stop());
        button.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.UP) {
                open(button);
                event.consume();
            }
        });
        return button;
    }

    private void open(Node button) {
        if (button.getScene() != null && !choice.isShowing()) {
            choice.show(button, Side.TOP, 0, 0);
        }
    }

    private Button choose(ReactionKind kind, ReactionKind mine) {
        Button button = Ui.button("", "quiet", () -> react(kind == mine ? null : kind));
        button.getStyleClass().add("reaction");
        if (kind == mine) {
            button.getStyleClass().add("chosen");
        }
        button.setGraphic(icon(kind, LARGE));
        button.setTooltip(new Tooltip(kind.label()));
        button.setAccessibleText(kind.label());
        return button;
    }

    private Button total(Reactions reactions) {
        HBox icons = new HBox(4);
        icons.setAlignment(Pos.CENTER_LEFT);
        reactions.kinds().forEach(kind -> icons.getChildren().add(icon(kind, SMALL)));
        Button button = Ui.button(String.valueOf(reactions.total()), "quiet", reactions.open() ? onPeople : () -> { });
        button.getStyleClass().add("reactions-total");
        button.setGraphic(icons);
        button.setTooltip(new Tooltip(reactions.summary()
                + (reactions.open() ? "" : ". Who reacted is no longer kept.")));
        button.setAccessibleText("Reactions: " + reactions.summary());
        return button;
    }

    /**
     * Reacts.
     * @param kind the reaction, or null to take the user's own back
     */
    final void react(ReactionKind kind) {
        opening.stop();
        choice.hide();
        onError.accept(null);
        setDisable(true);
        session.run(() -> session.posts().react(post, kind), now -> {
            setDisable(false);
            show(now);
        }, error -> {
            setDisable(false);
            onError.accept(error);
        });
    }
}
