package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.Admin;
import com.socialpath.superadmin.data.AdminStore;
import com.socialpath.superadmin.data.Person;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** Who administers the site, with appointing and removing. */
class AdminsView extends VBox {

    private final Tasks tasks;
    private final AdminStore store;
    private final TextField login = new TextField();
    private final Message message = new Message();
    private final VBox found = new VBox();
    private final VBox lists = new VBox(10);

    AdminsView(Tasks tasks, AdminStore store) {
        super(16);
        this.tasks = tasks;
        this.store = store;
        getStyleClass().add("page");

        Label name = new Label("Login of the new administrator");
        name.getStyleClass().add("field-name");
        name.setLabelFor(login);
        login.setOnAction(event -> find());
        HBox.setHgrow(login, Priority.ALWAYS);
        VBox appoint = new VBox(10, name, new HBox(10, login, Ui.button("Find", "primary", this::find)), message, found);
        appoint.getStyleClass().add("panel");
        getChildren().addAll(appoint, lists);
        load();
    }

    private void find() {
        String wanted = login.getText().strip();
        found.getChildren().clear();
        if (wanted.isEmpty()) {
            message.error("Enter a login.");
            return;
        }
        message.info("");
        tasks.run(() -> store.find(wanted), person -> person.ifPresentOrElse(
                each -> found.getChildren().setAll(new PersonRow(each, "", "Appoint", "primary",
                        "Make this person an administrator?", () -> appoint(each))),
                () -> message.error("Nobody has the login " + wanted + ".")), message::error);
    }

    private void appoint(Person person) {
        change(() -> store.appoint(person.login()), person.name() + " is an administrator now.");
    }

    private void remove(Person person) {
        change(() -> store.remove(person.login()), person.name() + " is no longer an administrator.");
    }

    private void change(Runnable change, String done) {
        setDisable(true);
        tasks.run(() -> {
            change.run();
            return null;
        }, nothing -> {
            setDisable(false);
            login.clear();
            found.getChildren().clear();
            message.info(done);
            load();
        }, error -> {
            setDisable(false);
            message.error(error);
            load();
        });
    }

    private void load() {
        tasks.run(store::all, this::show, message::error);
    }

    private void show(List<Admin> admins) {
        List<Admin> active = admins.stream().filter(Admin::active).toList();
        List<Admin> former = admins.stream().filter(admin -> !admin.active()).toList();
        lists.getChildren().setAll(Ui.label("Administrators: " + active.size(), "section"));
        active.forEach(admin -> lists.getChildren().add(new PersonRow(admin.person(),
                "since " + Ui.dateTime(admin.appointedAt()), "Remove", "danger",
                "Take the rights away?", () -> remove(admin.person()))));
        if (active.isEmpty()) {
            lists.getChildren().add(Ui.label("Nobody administers the site.", "panel", "muted"));
        }
        if (!former.isEmpty()) {
            lists.getChildren().add(Ui.label("Former: " + former.size(), "section"));
            former.forEach(admin -> lists.getChildren().add(new PersonRow(admin.person(),
                    "until " + Ui.dateTime(admin.removedAt()), "Appoint again", "soft",
                    "Make this person an administrator?", () -> appoint(admin.person()))));
        }
        lists.setAlignment(Pos.TOP_LEFT);
    }
}
