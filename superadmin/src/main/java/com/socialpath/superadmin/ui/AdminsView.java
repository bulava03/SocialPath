package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.Admin;
import com.socialpath.superadmin.data.AdminStore;
import com.socialpath.superadmin.data.OneTimeCode;
import com.socialpath.superadmin.data.Person;
import com.socialpath.superadmin.ui.PersonRow.Action;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.concurrent.Callable;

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
                each -> found.getChildren().setAll(new PersonRow(each, "", appointing(each, "Appoint", "primary"))),
                () -> message.error("Nobody has the login " + wanted + ".")), message::error);
    }

    private Action appointing(Person person, String text, String style) {
        return new Action(text, style, "Make this person an administrator?",
                () -> change(() -> store.appoint(person.login()), person.name() + " is an administrator now."));
    }

    private Action givingCode(Person person) {
        return new Action("New code", "soft", "Cancel the password and give a new code?",
                () -> change(() -> store.newCode(person.login()), "The old password of " + person.name() + " is cancelled."));
    }

    private Action removing(Person person) {
        return new Action("Remove", "danger", "Take the rights away?", () -> change(() -> {
            store.remove(person.login());
            return null;
        }, person.name() + " is no longer an administrator."));
    }

    /**
     * Carries out a change.
     * @param change the change; gives a code to be shown, or null
     * @param done what to say after it
     */
    private void change(Callable<OneTimeCode> change, String done) {
        setDisable(true);
        tasks.run(change, code -> {
            setDisable(false);
            login.clear();
            found.getChildren().clear();
            if (code != null) {
                found.getChildren().add(new CodeView(code));
            }
            message.info(done);
            load();
        }, error -> {
            setDisable(false);
            message.error(error);
            load();
        });
    }

    private static String work(Admin admin) {
        return admin.decisions() == 0 ? "" : " · decisions: " + admin.decisions() + ", appealed: " + admin.appealed()
                + ", mistaken: " + admin.mistaken();
    }

    private void load() {
        tasks.run(store::all, this::show, message::error);
    }

    private void show(List<Admin> admins) {
        List<Admin> active = admins.stream().filter(Admin::active).toList();
        List<Admin> former = admins.stream().filter(admin -> !admin.active()).toList();
        lists.getChildren().setAll(Ui.label("Administrators: " + active.size(), "section"));
        active.forEach(admin -> lists.getChildren().add(new PersonRow(admin.person(),
                "since " + Ui.dateTime(admin.appointedAt()) + (admin.hasPassword() ? "" : " · no password yet") + work(admin),
                givingCode(admin.person()), removing(admin.person()))));
        if (active.isEmpty()) {
            lists.getChildren().add(Ui.label("Nobody administers the site.", "panel", "muted"));
        }
        if (!former.isEmpty()) {
            lists.getChildren().add(Ui.label("Former: " + former.size(), "section"));
            former.forEach(admin -> lists.getChildren().add(new PersonRow(admin.person(),
                    "until " + Ui.dateTime(admin.removedAt()) + work(admin), appointing(admin.person(), "Appoint again", "soft"))));
        }
        lists.setAlignment(Pos.TOP_LEFT);
    }
}
