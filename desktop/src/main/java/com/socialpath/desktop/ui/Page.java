package com.socialpath.desktop.ui;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.concurrent.Callable;
import java.util.function.Function;

/** A page of the signed-in user: loads what it shows and scrolls as a whole. */
class Page extends StackPane {

    private final Session session;
    private final ScrollPane scroll = Ui.scroll(new StackPane());
    private Runnable onClose = () -> { };

    Page(Session session) {
        this.session = session;
        getChildren().add(scroll);
    }

    /**
     * A page whose content comes from one request.
     * @param session the session
     * @param request the request
     * @param content builds the content from the answer
     * @param <T> the type of the answer
     * @return the page, already loading
     */
    static <T> Page of(Session session, Callable<T> request, Function<T, Node> content) {
        Page page = new Page(session);
        page.load(request, content);
        return page;
    }

    final <T> void load(Callable<T> request, Function<T, Node> content) {
        show(notice(Ui.label("Loading…")));
        session.run(request, answer -> show(content.apply(answer)), error -> show(notice(Ui.label(error),
                Ui.button("Retry", "soft", () -> load(request, content)))));
    }

    final void show(Node content) {
        StackPane room = new StackPane(content);
        room.getStyleClass().add("page-room");
        room.setAlignment(javafx.geometry.Pos.TOP_CENTER);
        scroll.setContent(room);
        scroll.setVvalue(0);
        // Otherwise a field would take the focus, and the page would scroll to it.
        Platform.runLater(scroll::requestFocus);
    }

    private static Node notice(Node... lines) {
        VBox notice = new VBox(12, lines);
        notice.getStyleClass().add("empty-note");
        notice.setMaxWidth(600);
        return notice;
    }

    final Session session() {
        return session;
    }

    final ScrollPane scroll() {
        return scroll;
    }

    /**
     * Adds something to stop when the page is left.
     * @param action what stops it
     */
    final void onClose(Runnable action) {
        Runnable before = onClose;
        onClose = () -> {
            before.run();
            action.run();
        };
    }

    final void close() {
        onClose.run();
    }
}
