package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ApiException;
import com.socialpath.desktop.api.ServerUnavailableException;
import javafx.beans.value.ObservableValue;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Small parts all screens are made of. */
final class Ui {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private Ui() {
    }

    static Label label(String text, String... styles) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styles);
        label.setWrapText(true);
        // Without this a wrapped label may be cut to one line by a tight parent.
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    static Button button(String text, String style, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(style);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(event -> action.run());
        return button;
    }

    static Button wideButton(String text, String style, Runnable action) {
        Button button = button(text, style, action);
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }

    static Hyperlink link(String text, Runnable action) {
        Hyperlink link = new Hyperlink(text);
        link.setMinWidth(0);
        link.setOnAction(event -> {
            link.setVisited(false);
            action.run();
        });
        link.setWrapText(true);
        return link;
    }

    static TextField field(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    static Label fieldName(String text, Node field) {
        Label name = new Label(text);
        name.getStyleClass().add("field-name");
        name.setLabelFor(field);
        name.setMinWidth(Region.USE_PREF_SIZE);
        return name;
    }

    /**
     * Turns while something is loading.
     * @return the spinner
     */
    static ProgressIndicator spinner() {
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(44, 44);
        spinner.setAccessibleText("Loading");
        return spinner;
    }

    static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /**
     * Shows a node only under a condition; hidden, it takes no room.
     * @param node the node
     * @param condition when it is shown
     */
    static void showWhen(Node node, ObservableValue<Boolean> condition) {
        node.visibleProperty().bind(condition);
        node.managedProperty().bind(condition);
    }

    static void show(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    static ScrollPane scroll(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("page-scroll");
        return scroll;
    }

    static String date(Instant instant) {
        return DATE.format(instant.atZone(ZoneId.systemDefault()));
    }

    static String dateTime(Instant instant) {
        return DATE_TIME.format(instant.atZone(ZoneId.systemDefault()));
    }

    static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    /**
     * What to tell the user about an error.
     * @param error the error
     * @return the server's own words, or a general phrase for the unexpected
     */
    static String messageOf(Exception error) {
        if (error instanceof ApiException || error instanceof ServerUnavailableException
                || error instanceof UncheckedIOException) {
            return error.getMessage();
        }
        System.getLogger(Ui.class.getName()).log(System.Logger.Level.ERROR, "Unexpected error", error);
        return "Something went wrong. Please try again.";
    }
}
