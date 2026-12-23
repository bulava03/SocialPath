package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.AdminStore;
import com.socialpath.superadmin.data.LogEvent;
import com.socialpath.superadmin.data.LogReader;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/** What the superadmin has done, newest first. */
class LogView extends VBox {

    private static final int SHOWN = 200;

    private final Tasks tasks;
    private final AdminStore store;
    private final LogReader log;
    private final Message message = new Message();
    private final VBox events = new VBox(8);

    LogView(Tasks tasks, AdminStore store, LogReader log) {
        super(16);
        this.tasks = tasks;
        this.store = store;
        this.log = log;
        getStyleClass().add("page");
        HBox title = new HBox(10, Ui.label("Log", "section"), Ui.spacer(), Ui.button("Refresh", "soft", this::load));
        title.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(title, message, events);
        load();
    }

    private void load() {
        message.info("");
        // Asked first: an event that leaves the outbox in between is then in MongoDB.
        tasks.run(store::waitingEvents, waiting -> {
            if (waiting > 0) {
                message.info("On the way to the log: " + waiting + ". Refresh in a few seconds.");
            }
            tasks.run(() -> log.latest(SHOWN), this::show, message::error);
        }, message::error);
    }

    private void show(List<LogEvent> latest) {
        events.getChildren().setAll(latest.stream().map(LogView::row).toList());
        if (latest.isEmpty()) {
            events.getChildren().add(Ui.label("Nothing has been done yet.", "panel", "muted"));
        }
    }

    private static HBox row(LogEvent event) {
        HBox row = new HBox(12, Ui.label(event.action().label(),
                event.action() == LogEvent.Action.REMOVE_ADMIN ? "removed" : "appointed"),
                Ui.label(event.person().name() + " (" + event.person().login() + ")", "name"), Ui.spacer(),
                Ui.label(Ui.dateTime(event.at()), "muted"));
        row.getStyleClass().addAll("panel", "person");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
