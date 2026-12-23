package com.socialpath.superadmin.ui;

import atlantafx.base.theme.PrimerLight;
import com.socialpath.superadmin.SuperadminApp;
import com.socialpath.superadmin.data.LocalAddress;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The program's real window with the databases of the tests' stack
 * (docker-compose.e2e.yml), whose site carries the log to MongoDB.
 */
@Tag("e2e")
class SuperadminE2eTest {

    private static final LocalAddress MYSQL = LocalAddress.of("E2E_MYSQL", "127.0.0.1:3308");
    private static final LocalAddress MONGO = LocalAddress.of("E2E_MONGO", "127.0.0.1:27019");
    private static final String PASSWORD = "superadmin-for-tests";

    private final String login = "s" + Long.toString(System.nanoTime(), 36);
    private MainWindow window;
    private Stage stage;

    @BeforeAll
    static void startJavaFx() {
        CompletableFuture<Void> ready = new CompletableFuture<>();
        Platform.startup(() -> ready.complete(null));
        ready.join();
        Platform.setImplicitExit(false);
    }

    @BeforeEach
    void open() throws SQLException {
        owner("INSERT INTO users (login, password, first_name, last_name, email, phone) VALUES ('" + login
                + "', 'hash', 'Tester', '" + login + "', 'tester@example.com', '+12015550123')");
        open(MYSQL, MONGO);
    }

    private void open(LocalAddress mySql, LocalAddress mongo) {
        onScreen(() -> {
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            window = new MainWindow(mySql, mongo);
            stage = new Stage();
            stage.setScene(SuperadminApp.sceneOf(window));
            stage.show();
            return true;
        });
    }

    @AfterEach
    void close() throws SQLException {
        closeWindow();
        owner("DELETE FROM users WHERE login = '" + login + "'");
    }

    private void closeWindow() {
        onScreen(() -> {
            window.close();
            stage.close();
            return true;
        });
    }

    private static void owner(String sql) throws SQLException {
        try (Connection connection = asOwner(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static Connection asOwner() throws SQLException {
        return DriverManager.getConnection("jdbc:mysql://" + MYSQL + "/socialpath", "root", "root");
    }

    private boolean isAdmin() throws SQLException {
        try (Connection connection = asOwner(); Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(
                        "SELECT COUNT(*) FROM site_admins WHERE active AND login = '" + login + "'")) {
            row.next();
            return row.getInt(1) == 1;
        }
    }

    // ---------- working the window ----------

    private static <T> T onScreen(Callable<T> action) {
        CompletableFuture<T> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                done.complete(action.call());
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        return done.orTimeout(20, TimeUnit.SECONDS).join();
    }

    private static void collect(Node node, List<Node> into) {
        if (!node.isVisible()) {
            return;
        }
        into.add(node);
        if (node instanceof ScrollPane scroll) {
            collect(scroll.getContent(), into);
        } else if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collect(child, into));
        }
    }

    /**
     * Waits for something in the window.
     * @param what it, for the error
     * @param type its type
     * @param check whether it is the right one
     * @param inside in which part of the window
     * @param <T> its type
     * @return it
     */
    private <T extends Node> T await(String what, Class<T> type, Predicate<T> check, Predicate<Node> inside) {
        long end = System.currentTimeMillis() + 15_000;
        while (System.currentTimeMillis() < end) {
            T found = onScreen(() -> {
                List<Node> all = new ArrayList<>();
                collect(window, all);
                for (Node part : all.stream().filter(inside).toList()) {
                    List<Node> nodes = new ArrayList<>();
                    collect(part, nodes);
                    for (Node node : nodes) {
                        if (type.isInstance(node) && !node.isDisabled() && check.test(type.cast(node))) {
                            return type.cast(node);
                        }
                    }
                }
                return null;
            });
            if (found != null) {
                return found;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("Not there: " + what);
    }

    private void sees(String text) {
        await("\"" + text + "\"", Label.class, label -> label.getText().contains(text), node -> node == window);
    }

    private void click(String text) {
        click(text, node -> node == window);
    }

    private void click(String text, Predicate<Node> inside) {
        Button button = await("the button " + text, Button.class, each -> each.getText().equals(text), inside);
        onScreen(() -> {
            button.fire();
            return true;
        });
    }

    private boolean isPersonsRow(Node node) {
        return node instanceof PersonRow && login.equals(node.getAccessibleText());
    }

    private void type(String text) {
        TextField field = await("a field", TextField.class, each -> true, node -> node == window);
        onScreen(() -> {
            field.setText(text);
            return true;
        });
    }

    private void signIn() {
        type(PASSWORD);
        click("Sign in");
        sees("Administrators: ");
    }

    // ---------- the tests ----------

    @Test
    void someone_IsAppointed_Removed_AndAppointedAgain() throws SQLException {
        signIn();
        type(login);
        click("Find");
        click("Appoint", this::isPersonsRow);
        assertEquals(false, isAdmin(), "nothing happens before the answer");
        click("Yes", this::isPersonsRow);
        sees("Tester " + login + " is an administrator now.");
        assertEquals(true, isAdmin());

        type(login);
        click("Find");
        click("Appoint", this::isPersonsRow);
        click("Yes", this::isPersonsRow);
        sees("is an administrator already.");

        click("Lock");
        signIn();
        click("Remove", this::isPersonsRow);
        click("Cancel", this::isPersonsRow);
        click("Remove", this::isPersonsRow);
        click("Yes", this::isPersonsRow);
        sees("is no longer an administrator.");
        assertEquals(false, isAdmin());

        click("Appoint again", this::isPersonsRow);
        click("Yes", this::isPersonsRow);
        sees("is an administrator now.");
        assertEquals(true, isAdmin());
    }

    @Test
    void everyAction_IsInTheLog() throws InterruptedException {
        signIn();
        type(login);
        click("Find");
        click("Appoint", this::isPersonsRow);
        click("Yes", this::isPersonsRow);
        click("Remove", this::isPersonsRow);
        click("Yes", this::isPersonsRow);
        sees("is no longer an administrator.");
        // The site takes the events to MongoDB every few seconds.
        Thread.sleep(7_000);
        click("Log");
        sees("(" + login + ")");
        assertEquals(List.of("Removed", "Appointed"), onScreen(() -> {
            List<Node> all = new ArrayList<>();
            collect(window, all);
            return all.stream().filter(node -> node.getStyleClass().contains("person"))
                    .map(node -> ((Parent) node).getChildrenUnmodifiable())
                    .filter(row -> ((Label) row.get(1)).getText().contains(login))
                    .map(row -> ((Label) row.get(0)).getText()).toList();
        }));
    }

    @Test
    void aWrongPassword_AndAnUnknownLogin_AreTold() {
        type("not the password");
        click("Sign in");
        sees("The password is wrong.");
        signIn();
        type("nobody-at-all");
        click("Find");
        sees("Nobody has the login nobody-at-all.");
    }

    @Test
    void withoutTheLog_AdministratorsAreStillManaged() {
        closeWindow();
        open(MYSQL, new LocalAddress("127.0.0.1", 9));
        signIn();
        click("Log");
        sees("The log cannot be read now");
        click("Administrators");
        type(login);
        click("Find");
        click("Appoint", this::isPersonsRow);
        click("Yes", this::isPersonsRow);
        sees("is an administrator now.");
    }

    @Test
    void withoutTheDatabase_ThisIsTold() {
        closeWindow();
        open(new LocalAddress("127.0.0.1", 9), MONGO);
        type(PASSWORD);
        click("Sign in");
        sees("The database does not answer.");
    }
}
