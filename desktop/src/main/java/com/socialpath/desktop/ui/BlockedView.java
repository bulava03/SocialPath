package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ModerationApi;
import com.socialpath.desktop.model.Block;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.concurrent.Callable;
import java.util.function.BiFunction;

/**
 * The window while the account is blocked: the block, and with it the
 * decisions, reports and notifications. A final block without an end leaves
 * only the block itself.
 */
class BlockedView extends BorderPane {

    private final Session session;
    private final Runnable onLifted;
    private final Runnable onSignOut;
    private final HBox header = new HBox(8);

    /**
     * Creates the view.
     * @param session the session
     * @param block the block
     * @param onLifted runs when the account turns out not to be blocked any more
     * @param onSignOut signs out
     */
    BlockedView(Session session, Block block, Runnable onLifted, Runnable onSignOut) {
        this.session = session;
        this.onLifted = onLifted;
        this.onSignOut = onSignOut;
        getStyleClass().add("page");
        header.getStyleClass().add("page-header");
        setTop(header);
        show(block, new VBox());
        openDecisions(null);
    }

    void close() {
        session.end();
    }

    private void openDecisions(Long appeal) {
        open(session.moderation()::decisions,
                (block, decisions) -> DecisionList.of(decisions, session, appeal, block.permanent(), () -> openDecisions(null)));
    }

    private void openReports() {
        open(session.moderation()::reports, (block, reports) -> ModerationPages.reportList(reports, null));
    }

    private void openNotifications() {
        open(session.moderation()::notifications,
                (block, latest) -> ModerationPages.notificationList(latest, this::openDecisions, this::openReports));
    }

    /**
     * Shows a list under the block, which is asked about anew each time: it may have changed or be over.
     * @param request loads what the list shows
     * @param content builds it
     * @param <T> the type of the answer
     */
    private <T> void open(Callable<T> request, BiFunction<Block, T, VBox> content) {
        ModerationApi api = session.moderation();
        session.run(api::overview, now -> {
            if (now.block() == null) {
                onLifted.run();
            } else if (now.block().lastWord()) {
                show(now.block(), new VBox());
            } else {
                session.run(request, answer -> show(now.block(), content.apply(now.block(), answer)), this::fail);
            }
        }, this::fail);
    }

    private void fail(String error) {
        FormMessage message = new FormMessage();
        message.error(error);
        setCenter(onCard(message, Ui.button("Retry", "soft", () -> openDecisions(null))));
    }

    private void show(Block block, VBox list) {
        header.getChildren().setAll(Ui.label("SocialPath", "brand"), Ui.spacer());
        if (!block.lastWord()) {
            header.getChildren().addAll(link("Decisions", () -> openDecisions(null)), link("My reports", this::openReports),
                    link("Notifications", this::openNotifications));
        }
        header.getChildren().add(link("Log out", onSignOut));
        setCenter(list.getChildren().isEmpty() ? onCard(new BlockPanel(block)) : onCard(new BlockPanel(block), list));
    }

    private static Button link(String text, Runnable action) {
        return Ui.button(text, "header-link", action);
    }

    private static Node onCard(Node... content) {
        VBox card = new VBox(20, content);
        card.getStyleClass().add("form-card");
        card.setMaxSize(EntryCard.WIDTH, USE_PREF_SIZE);
        StackPane room = new StackPane(card);
        room.getStyleClass().add("page-room");
        room.setAlignment(javafx.geometry.Pos.TOP_CENTER);
        return Ui.scroll(room);
    }
}
