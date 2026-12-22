package com.socialpath.desktop.ui;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.scene.Node;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Moves between pages and remembers the way back. Pages are opened anew
 * each time, so going back shows the current state, not an old one.
 */
class Navigator {

    private static final int REMEMBERED = 50;

    private final Session session;
    private final Consumer<Node> show;
    private final Deque<Supplier<Page>> before = new ArrayDeque<>();
    private final ReadOnlyBooleanWrapper canGoBack = new ReadOnlyBooleanWrapper();
    private Supplier<Page> current;
    private Page page;

    Navigator(Session session, Consumer<Node> show) {
        this.session = session;
        this.show = show;
    }

    void home() {
        openUser(session.login());
    }

    void openUser(String login) {
        open(() -> new Page(session));
    }

    void openProfileForm() {
        open(() -> new Page(session));
    }

    void openSecurity(SecurityTab tab) {
        open(() -> new Page(session));
    }

    void openNewGroup() {
        open(() -> new Page(session));
    }

    void back() {
        if (!before.isEmpty()) {
            current = before.pop();
            showCurrent();
        }
    }

    void reload() {
        showCurrent();
    }

    void close() {
        if (page != null) {
            page.close();
            page = null;
        }
    }

    ReadOnlyBooleanProperty canGoBackProperty() {
        return canGoBack.getReadOnlyProperty();
    }

    private void open(Supplier<Page> next) {
        if (current != null) {
            before.push(current);
            if (before.size() > REMEMBERED) {
                before.removeLast();
            }
        }
        current = next;
        showCurrent();
    }

    private void showCurrent() {
        close();
        page = current.get();
        canGoBack.set(!before.isEmpty());
        show.accept(page);
    }
}
