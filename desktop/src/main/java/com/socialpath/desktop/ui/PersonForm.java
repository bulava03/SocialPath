package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Option;
import com.socialpath.desktop.model.ProfileForm;
import com.socialpath.desktop.model.Reference;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import java.time.Year;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

/** The fields about a person that registration and the profile share, in two columns: names and fields. */
class PersonForm extends GridPane {

    private static final int FIRST_YEAR = 1900;

    private final TextField firstName = new TextField();
    private final TextField lastName = new TextField();
    private final OptionBox phoneRegion;
    private final TextField phoneNumber = Ui.field("Number");
    private final TextField email = new TextField();
    private final TextField day = Ui.field("Day");
    private final OptionBox month = new OptionBox("Month", IntStream.rangeClosed(1, 12).mapToObj(number ->
            new Option(String.valueOf(number), java.time.Month.of(number).getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                    null)).toList());
    private final OptionBox year = new OptionBox("Year", IntStream.iterate(Year.now().getValue(),
            number -> number >= FIRST_YEAR, number -> number - 1)
            .mapToObj(number -> new Option(String.valueOf(number), String.valueOf(number), null)).toList());
    private final OptionBox country;
    private final TextField region = new TextField();
    private final TextField city = new TextField();
    private final TextField education = new TextField();
    private final TextField workplace = new TextField();

    PersonForm(Reference reference) {
        getStyleClass().add("form-grid");
        phoneRegion = new OptionBox("Code", reference.phoneRegions());
        country = new OptionBox("Country", reference.countryOptions());
        ColumnConstraints names = new ColumnConstraints();
        names.setHalignment(HPos.LEFT);
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setFillWidth(true);
        getColumnConstraints().addAll(names, fields);
    }

    void addNames() {
        row("First name", firstName);
        row("Last name", lastName);
    }

    void addPhone() {
        phoneRegion.setPrefWidth(190);
        phoneRegion.setMinWidth(120);
        phoneNumber.setMinWidth(110);
        HBox.setHgrow(phoneNumber, Priority.ALWAYS);
        row("Phone number", new HBox(8, phoneRegion, phoneNumber));
    }

    void addEmail() {
        row("Email", email);
    }

    void addAbout() {
        day.setPrefWidth(70);
        day.setMinWidth(60);
        HBox.setHgrow(month, Priority.ALWAYS);
        year.setPrefWidth(120);
        year.setMinWidth(110);
        row("Date of birth", new HBox(8, day, month, year));
        row("Country", country);
        row("Region", region);
        row("City", city);
        row("Education", education);
        row("Workplace", workplace);
    }

    void row(String name, Node field) {
        addRow(getRowCount(), Ui.fieldName(name, field), field);
    }

    void hint(Node hint) {
        add(hint, 1, getRowCount());
    }

    void fill(ProfileForm stored) {
        firstName.setText(stored.firstName());
        lastName.setText(stored.lastName());
        phoneRegion.select(stored.phoneRegion());
        phoneNumber.setText(stored.phoneNumber());
        email.setText(stored.email());
        day.setText(stored.day());
        month.select(stored.month());
        year.select(stored.year());
        country.select(stored.countryCode());
        region.setText(stored.region());
        city.setText(stored.city());
        education.setText(stored.education());
        workplace.setText(stored.workplace());
    }

    /**
     * The fields under the names the server expects.
     * @return the values; what is not chosen is left out
     */
    Map<String, String> values() {
        Map<String, String> values = new TreeMap<>();
        put(values, "firstName", firstName.getText());
        put(values, "lastName", lastName.getText());
        put(values, "phoneRegion", phoneRegion.code());
        put(values, "phoneNumber", phoneNumber.getText());
        put(values, "email", email.getText());
        put(values, "day", day.getText());
        put(values, "month", month.code());
        put(values, "year", year.code());
        put(values, "countryCode", country.code());
        put(values, "region", region.getText());
        put(values, "city", city.getText());
        put(values, "education", education.getText());
        put(values, "workplace", workplace.getText());
        return values;
    }

    private static void put(Map<String, String> values, String name, String value) {
        if (value != null) {
            values.put(name, value.strip());
        }
    }
}
