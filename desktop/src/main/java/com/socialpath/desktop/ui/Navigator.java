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
    private final ListPages lists;
    private final Deque<Supplier<Page>> before = new ArrayDeque<>();
    private final ReadOnlyBooleanWrapper canGoBack = new ReadOnlyBooleanWrapper();
    private Supplier<Page> current;
    private Page page;

    Navigator(Session session, Consumer<Node> show) {
        this.session = session;
        this.show = show;
        lists = new ListPages(session, this);
    }

    void home() {
        openUser(session.login());
    }

    void openUser(String login) {
        open(() -> UserPage.of(session, this, login));
    }

    void openFriends(String login) {
        open(() -> lists.friends(login));
    }

    void openGroups(String login) {
        open(() -> lists.groups(login));
    }

    void openFriendRequests() {
        open(lists::friendRequests);
    }

    void openSearch(String text) {
        open(() -> lists.search(text));
    }

    void openGroup(long id) {
        open(() -> GroupPage.of(session, this, id));
    }

    void openMembers(long groupId) {
        open(() -> lists.members(groupId));
    }

    void openAdmins(long groupId) {
        open(() -> lists.admins(groupId));
    }

    void openNewGroup() {
        open(() -> GroupFormPage.create(session, this));
    }

    void openGroupForm(long id) {
        open(() -> GroupFormPage.edit(session, this, id));
    }

    void openProfileForm() {
        open(() -> ProfileFormPage.of(session, this));
    }

    void openSecurity(SecurityTab tab) {
        open(() -> SecurityPage.of(session, this, tab));
    }

    void openReports() {
        open(() -> ModerationPages.reports(session, this));
    }

    /**
     * Opens the notifications.
     * @param onRead runs when they have been read
     */
    void openNotifications(Runnable onRead) {
        open(() -> ModerationPages.notifications(session, this, onRead));
    }

    /**
     * Opens the decisions about the user.
     * @param appeal the decision to appeal against, or null
     */
    void openDecisions(Long appeal) {
        open(() -> ModerationPages.decisions(session, this, appeal));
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
