package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.AdminStore;
import com.socialpath.superadmin.data.LocalAddress;
import com.socialpath.superadmin.data.LogReader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;

/** Everything in the window: first the password, then the administrators and the log. */
public class MainWindow extends BorderPane implements AutoCloseable {

    private final Tasks tasks = new Tasks();
    private final LocalAddress mySql;
    private final LocalAddress mongo;
    private final HBox header = new HBox(8);

    /**
     * Creates the window's contents.
     * @param mySql where the site's database is
     * @param mongo where the log is
     */
    public MainWindow(LocalAddress mySql, LocalAddress mongo) {
        this.mySql = mySql;
        this.mongo = mongo;
        getStyleClass().add("window");
        header.getStyleClass().add("header");
        header.setAlignment(Pos.CENTER_LEFT);
        setTop(header);
        showSignIn();
    }

    private void showSignIn() {
        setHeader();
        setCenter(new StackPane(new SignInView(tasks, password -> new AdminStore(mySql, password),
                (store, password) -> showAdmins(store, new LogReader(mongo, password)))));
    }

    private void showAdmins(AdminStore store, LogReader log) {
        setHeader(tab("Administrators", true, () -> { }), tab("Log", false, () -> showLog(store, log)),
                Ui.spacer(), lock());
        setCenter(scroll(new AdminsView(tasks, store)));
    }

    private void showLog(AdminStore store, LogReader log) {
        setHeader(tab("Administrators", false, () -> showAdmins(store, log)), tab("Log", true, () -> { }),
                Ui.spacer(), lock());
        setCenter(scroll(new LogView(tasks, store, log)));
    }

    // Forgets the password: it is kept nowhere but in the opened views.
    private Button lock() {
        return Ui.button("Lock", "tab", this::showSignIn);
    }

    private void setHeader(Node... buttons) {
        header.getChildren().setAll(Ui.label("SocialPath Superadmin", "brand"));
        header.getChildren().addAll(buttons);
    }

    private static Button tab(String text, boolean open, Runnable action) {
        Button tab = Ui.button(text, "tab", action);
        if (open) {
            tab.getStyleClass().add("open");
        }
        return tab;
    }

    private static ScrollPane scroll(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return scroll;
    }

    /** Stops whatever is still running. */
    @Override
    public void close() {
        tasks.close();
    }
}
