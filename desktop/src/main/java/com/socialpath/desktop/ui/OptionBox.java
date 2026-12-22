package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Option;
import javafx.animation.PauseTransition;
import javafx.scene.control.ComboBox;
import javafx.scene.input.KeyEvent;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;

/** A drop-down list of options. Typing the beginning of a word selects its entry, as in a browser. */
class OptionBox extends ComboBox<Option> {

    private final StringBuilder typed = new StringBuilder();
    private final PauseTransition pause = new PauseTransition(Duration.seconds(1));

    /**
     * Creates the list.
     * @param empty the first entry, which stands for "nothing chosen", or null for none
     * @param options the entries
     */
    OptionBox(String empty, List<Option> options) {
        if (empty != null) {
            getItems().add(new Option(null, empty, null));
        }
        getItems().addAll(options);
        getSelectionModel().selectFirst();
        getStyleClass().add("option-box");
        setVisibleRowCount(12);
        setMaxWidth(Double.MAX_VALUE);
        pause.setOnFinished(event -> typed.setLength(0));
        addEventHandler(KeyEvent.KEY_TYPED, this::jump);
    }

    String code() {
        return getValue() == null ? null : getValue().code();
    }

    void select(String code) {
        getItems().stream().filter(option -> code != null && code.equals(option.code())).findFirst()
                .ifPresentOrElse(this::setValue, () -> getSelectionModel().selectFirst());
    }

    private void jump(KeyEvent event) {
        String key = event.getCharacter();
        if (key.isEmpty() || key.charAt(0) <= ' ' && typed.isEmpty() || Character.isISOControl(key.charAt(0))) {
            return;
        }
        typed.append(key.toLowerCase(Locale.ROOT));
        pause.playFromStart();
        find(getItems(), typed.toString()).ifPresent(this::setValue);
    }

    static java.util.Optional<Option> find(List<Option> options, String start) {
        return options.stream().filter(option -> option.code() != null && startsAWord(option.label(), start))
                .findFirst();
    }

    private static boolean startsAWord(String label, String start) {
        String text = label.toLowerCase(Locale.ROOT);
        int at = text.indexOf(start);
        return at == 0 || at > 0 && !Character.isLetterOrDigit(text.charAt(at - 1));
    }
}
