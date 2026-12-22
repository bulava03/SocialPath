package com.socialpath.desktop.ui;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * A part of the window: a card, a post, or all of it. Things are found by
 * what the user reads. Everything waits a while for what is not there yet,
 * and looks it up anew each time, as pages are rebuilt after every change.
 */
class Part {

    private static final long PATIENCE = 20_000;

    private final String name;
    private final Supplier<List<? extends Node>> found;

    Part(String name, Supplier<List<? extends Node>> found) {
        this.name = name;
        this.found = found;
    }

    /**
     * Waits until something is so.
     * @param what it, for the error
     * @param check gives null while it is not, on the JavaFX thread
     * @param <T> the type of its result
     * @return the result
     */
    static <T> T await(String what, Callable<T> check) {
        return await(what, PATIENCE, check);
    }

    static <T> T await(String what, long patience, Callable<T> check) {
        long end = System.currentTimeMillis() + patience;
        while (true) {
            T result = Program.onScreen(check);
            if (result != null) {
                return result;
            }
            if (System.currentTimeMillis() > end) {
                throw new AssertionError("Not there: " + what);
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    private static Boolean yes(boolean so) {
        return so ? true : null;
    }

    private static void collect(Node node, List<Node> into) {
        if (!node.isVisible()) {
            return;
        }
        into.add(node);
        if (node instanceof ScrollPane scroll && scroll.getContent() != null) {
            collect(scroll.getContent(), into);
        } else if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collect(child, into));
        }
    }

    private static Stream<Node> inside(Node node) {
        List<Node> nodes = new ArrayList<>();
        collect(node, nodes);
        return nodes.stream();
    }

    /**
     * Everything of a kind that is shown here. On the JavaFX thread only.
     * @param type the kind
     * @param <T> the kind
     * @return the nodes, in reading order
     */
    <T> List<T> all(Class<T> type) {
        List<? extends Node> parts = found.get();
        return parts.isEmpty() ? List.of() : inside(parts.getFirst()).filter(type::isInstance).map(type::cast).toList();
    }

    // What is typed in a field does not count: it is not sent yet.
    private static String textOf(Node node) {
        return switch (node) {
            case Labeled labeled -> labeled.getText();
            case OptionBox options -> options.getValue() == null ? null : options.getValue().label();
            default -> null;
        };
    }

    private boolean shows(String text) {
        return all(Node.class).stream().map(Part::textOf).anyMatch(shown -> shown != null && shown.contains(text));
    }

    void sees(String text) {
        sees(text, PATIENCE);
    }

    void sees(String text, long patience) {
        await("\"" + text + "\" in " + name, patience, () -> yes(shows(text)));
    }

    /**
     * Something is not shown, or goes away soon. What may still appear is to be waited for first.
     * @param text the text
     */
    void doesNotSee(String text) {
        await("no \"" + text + "\" in " + name, () -> yes(!found.get().isEmpty() && !shows(text)));
    }

    /**
     * How many times a text is shown, exactly it.
     * @param text the text
     * @return the number
     */
    long count(String text) {
        return Program.onScreen(() -> all(Node.class).stream().filter(node -> text.equals(textOf(node))).count());
    }

    /**
     * How many avatars here are pictures of one color.
     * @param color the color
     * @return the number
     */
    long avatars(Color color) {
        return Program.onScreen(() -> all(Avatar.class).stream().flatMap(Part::inside)
                .filter(node -> node instanceof CoverImage cover && isOf(cover.getImage(), color)).count());
    }

    /**
     * Whether the middle of a picture has a color, or nearly: saving as JPEG changes it a little.
     * @param image the picture
     * @param color the color
     * @return true when it has
     */
    static boolean isOf(Image image, Color color) {
        Color middle = image.getPixelReader().getColor((int) image.getWidth() / 2, (int) image.getHeight() / 2);
        return Math.abs(middle.getRed() - color.getRed()) + Math.abs(middle.getGreen() - color.getGreen())
                + Math.abs(middle.getBlue() - color.getBlue()) < 0.1;
    }

    void click(String text) {
        ButtonBase button = await("the button \"" + text + "\" in " + name, () -> all(ButtonBase.class).stream()
                .filter(each -> text.equals(each.getText()) || text.equals(each.getAccessibleText()))
                .filter(each -> !each.isDisabled()).findFirst().orElse(null));
        Program.onScreen(() -> {
            button.fire();
            return true;
        });
    }

    /**
     * Opens a person's or a group's page from a list.
     * @param cardName the name on the card
     */
    void open(String cardName) {
        ListCard card = await("the card of " + cardName, () -> all(ListCard.class).stream()
                .filter(each -> cardName.equals(each.getAccessibleText())).findFirst().orElse(null));
        Program.onScreen(() -> {
            Event.fireEvent(card, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false,
                    false));
            return true;
        });
    }

    /**
     * Fills in a field.
     * @param field the label before it, or the hint inside it
     * @param text what to type
     */
    void type(String field, String text) {
        with(TextInputControl.class, field, input -> input.setText(text));
    }

    void choose(String field, String code) {
        with(OptionBox.class, field, options -> options.select(code));
    }

    private <T extends Node> void with(Class<T> type, String field, Consumer<T> action) {
        T input = await("the field \"" + field + "\" in " + name, () -> Stream.concat(
                all(Label.class).stream().filter(label -> field.equals(label.getText())).map(Label::getLabelFor)
                        .filter(node -> node != null).flatMap(Part::inside).filter(type::isInstance).map(type::cast),
                all(type).stream().filter(node -> node instanceof TextInputControl text
                        && field.equals(text.getPromptText()))).filter(node -> !node.isDisabled())
                .findFirst().orElse(null));
        Program.onScreen(() -> {
            action.accept(input);
            return true;
        });
    }

    /**
     * Works on something that no button gives a test, such as a chosen file.
     * @param type the control
     * @param action what to do with the first one
     * @param <T> the control
     */
    <T extends Node> void use(Class<T> type, Consumer<T> action) {
        T control = await(type.getSimpleName() + " in " + name, () -> all(type).stream().findFirst().orElse(null));
        Program.onScreen(() -> {
            action.accept(control);
            return true;
        });
    }

    /**
     * The card of a person or a group in a list.
     * @param cardName the name on it
     * @return the card
     */
    Part card(String cardName) {
        return new Part("the card of " + cardName, () -> all(ListCard.class).stream()
                .filter(each -> cardName.equals(each.getAccessibleText())).toList());
    }

    /**
     * The innermost post or comment with a text, its replies included.
     * @param text the text
     * @return the post
     */
    Part post(String text) {
        return new Part("the post \"" + text + "\"", () -> all(PostView.class).stream()
                .filter(post -> inside(post).anyMatch(node -> text.equals(textOf(node)))).toList().reversed());
    }
}
