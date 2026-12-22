package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Themes;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Makes the user's own theme: the window shows it at once, and only "Save my theme" keeps it. */
class OwnThemeForm extends VBox {

    private static final Map<String, String> ACCENTS = pairs("Orange", "#e37f22", "Red", "#c8423b", "Pink", "#c4447c",
            "Violet", "#7a62c9", "Blue", "#2f78c4", "Teal", "#4fb3a5", "Green", "#5d9a4c");
    private static final Map<String, String> FILLS = pairs("Slate", "#22333b", "Night", "#15181d", "Plum", "#3c2a3f",
            "Sand", "#d9cbb3", "Mist", "#c5d3da", "Snow", "#f1f3f4");
    private static final Map<String, String> BASES = pairs("Light", "false", "Dark", "true");
    private static final Map<String, String> BACKGROUNDS = pairs("SocialPath picture", "PICTURE", "One color", "COLOR",
            "My photo", "PHOTO");
    private static final String PHOTO = "PHOTO";

    private final Session session;
    private final ThemePicture picture;
    private final FormMessage message;
    private final Consumer<Themes> onSaved;
    private final Themes.Custom saved;
    private final GridPane rows = new GridPane();
    // A slider asks for new colors many times a second: only the last question matters.
    private final PauseTransition soon = new PauseTransition(Duration.millis(60));
    private Themes.Custom settings;
    private Path photo;
    private Image photoImage;
    private int asked;

    OwnThemeForm(Session session, Themes.Custom saved, ThemePicture picture, FormMessage message,
                 Consumer<Themes> onSaved) {
        super(14);
        this.session = session;
        this.saved = saved;
        this.settings = saved;
        this.picture = picture;
        this.message = message;
        this.onSaved = onSaved;
        rows.getStyleClass().add("form-grid");
        soon.setOnFinished(event -> preview());
        Hyperlink undo = Ui.link("Undo changes", this::undo);
        HBox buttons = new HBox(20, Ui.button("Save my theme", "primary", this::save), undo);
        buttons.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(Ui.label("Make it yours", "list-title"), rows,
                Ui.label("Text on buttons and links adjusts to your color, so it stays readable.", "form-hint"), buttons);
        fill();
    }

    private void fill() {
        rows.getChildren().clear();
        row("Base", options(BASES, String.valueOf(settings.dark()), value -> change(with(
                Boolean.parseBoolean(value), settings.accent(), settings.background(), settings.fill()), true)));
        row("Main color", dots(ACCENTS, () -> settings.accent(), value -> change(with(
                settings.dark(), value, settings.background(), settings.fill()), false)));
        row("Background", options(BACKGROUNDS, settings.background(), value -> change(with(
                settings.dark(), settings.accent(), value, settings.fill()), true)));
        if (settings.background().equals("COLOR")) {
            row("Its color", dots(FILLS, () -> settings.fill(), value -> change(with(
                    settings.dark(), settings.accent(), settings.background(), value), false)));
        } else if (settings.background().equals(PHOTO)) {
            row("Photo", new HBox(12, Ui.button("Choose a photo", "soft", this::choosePhoto), photoNote()));
        }
        row("Solid panels", slider(75, 100, settings.panelOpacity(), "%", value -> change(new Themes.Custom(
                settings.dark(), settings.accent(), settings.background(), settings.fill(), settings.photoId(), value,
                settings.cornerRadius()), false)));
        row("Round corners", slider(0, 28, settings.cornerRadius(), " px", value -> change(new Themes.Custom(
                settings.dark(), settings.accent(), settings.background(), settings.fill(), settings.photoId(),
                settings.panelOpacity(), value), false)));
    }

    private Themes.Custom with(boolean dark, String accent, String background, String fill) {
        return new Themes.Custom(dark, accent, background, fill, settings.photoId(), settings.panelOpacity(),
                settings.cornerRadius());
    }

    private void row(String name, Node field) {
        int line = rows.getRowCount();
        rows.add(Ui.fieldName(name, field), 0, line);
        rows.add(field, 1, line);
        GridPane.setHgrow(field, Priority.ALWAYS);
    }

    private static Node options(Map<String, String> options, String chosen, Consumer<String> onChosen) {
        FlowPane buttons = new FlowPane(6, 6);
        options.forEach((label, value) -> {
            Button button = Ui.button(label, "theme-option", () -> onChosen.accept(value));
            if (value.equals(chosen)) {
                button.getStyleClass().add("chosen");
            }
            buttons.getChildren().add(button);
        });
        return buttons;
    }

    private static Node dots(Map<String, String> colors, Supplier<String> chosen, Consumer<String> onChosen) {
        FlowPane dots = new FlowPane(4, 4);
        ColorPicker other = new ColorPicker(Color.web(chosen.get()));
        other.setStyle("-fx-color-label-visible: false;");
        other.setAccessibleText("Any other color");
        Runnable mark = () -> dots.getChildren().forEach(dot -> {
            dot.getStyleClass().remove("chosen");
            if (chosen.get().equalsIgnoreCase((String) dot.getUserData())) {
                dot.getStyleClass().add("chosen");
            }
        });
        colors.forEach((name, value) -> {
            Button dot = Ui.button("", "theme-dot", () -> {
                other.setValue(Color.web(value));
                onChosen.accept(value);
                mark.run();
            });
            dot.setGraphic(new Circle(15, Color.web(value)));
            dot.setAccessibleText(name);
            dot.setUserData(value);
            dots.getChildren().add(dot);
        });
        other.setOnAction(event -> {
            onChosen.accept(hex(other.getValue()));
            mark.run();
        });
        HBox any = new HBox(8, Ui.label("Any other"), other);
        any.setAlignment(Pos.CENTER_LEFT);
        dots.getChildren().add(any);
        dots.setRowValignment(VPos.CENTER);
        mark.run();
        return dots;
    }

    private static Node slider(int least, int most, int value, String unit, Consumer<Integer> onMoved) {
        Slider slider = new Slider(least, most, value);
        Label shown = Ui.label(value + unit, "muted");
        shown.setMinWidth(52);
        slider.valueProperty().addListener((property, before, now) -> {
            int whole = (int) Math.round(now.doubleValue());
            if (whole != Math.round(before.doubleValue())) {
                shown.setText(whole + unit);
                onMoved.accept(whole);
            }
        });
        HBox.setHgrow(slider, Priority.ALWAYS);
        HBox row = new HBox(14, slider, shown);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Label photoNote() {
        String text = photo != null ? photo.getFileName().toString()
                : settings.photoId() != null ? "Without a new one, your last photo stays." : "";
        Label note = Ui.label(text, "form-hint");
        note.setPadding(new Insets(9, 0, 0, 0));
        return note;
    }

    private void choosePhoto() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a photo");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Photos",
                MediaRules.patterns(MediaRules.AVATARS)));
        File file = chooser.showOpenDialog(getScene().getWindow());
        if (file != null) {
            usePhoto(file.toPath());
        }
    }

    void usePhoto(Path file) {
        photo = file;
        Image image = new Image(file.toUri().toString(), 2560, 2560, true, true, false);
        // HEIC and the like are shown only once the server has converted them.
        photoImage = image.isError() ? null : image;
        fill();
        preview();
    }

    private void change(Themes.Custom changed, boolean newRows) {
        settings = changed;
        if (newRows) {
            fill();
        }
        soon.playFromStart();
    }

    private void preview() {
        Themes.Custom tried = settings;
        int question = ++asked;
        session.run(() -> session.theme().preview(tried), palette -> {
            if (question == asked && getScene() != null) {
                session.themes().preview(palette, tried.background().equals(PHOTO) ? photoImage : null);
                picture.show(palette);
            }
        }, message::error);
    }

    private void undo() {
        photo = null;
        photoImage = null;
        message.clear();
        change(saved, true);
    }

    private void save() {
        message.clear();
        soon.stop();
        asked++;
        setDisable(true);
        Themes.Custom sent = settings;
        Path file = sent.background().equals(PHOTO) ? photo : null;
        session.run(() -> session.theme().saveCustom(sent, file), themes -> {
            setDisable(false);
            onSaved.accept(themes);
        }, error -> {
            setDisable(false);
            message.error(error);
        });
    }

    private static String hex(Color color) {
        return "#%02x%02x%02x".formatted(Math.round(color.getRed() * 255), Math.round(color.getGreen() * 255),
                Math.round(color.getBlue() * 255));
    }

    private static Map<String, String> pairs(String... namesAndValues) {
        Map<String, String> pairs = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            pairs.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return pairs;
    }
}
