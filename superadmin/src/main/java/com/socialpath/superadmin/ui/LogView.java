package com.socialpath.superadmin.ui;

import com.socialpath.superadmin.data.AdminStore;
import com.socialpath.superadmin.data.LogEvent;
import com.socialpath.superadmin.data.LogEvent.Journal;
import com.socialpath.superadmin.data.LogReader;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** What the superadmin and the administrators have done, newest first. */
class LogView extends VBox {

    private static final int SHOWN = 200;

    private final Tasks tasks;
    private final AdminStore store;
    private final LogReader log;
    private final Message message = new Message();
    private final VBox events = new VBox(8);
    private Journal journal = Journal.SUPERADMIN_ACTIONS;

    LogView(Tasks tasks, AdminStore store, LogReader log) {
        super(16);
        this.tasks = tasks;
        this.store = store;
        this.log = log;
        getStyleClass().add("page");
        HBox title = new HBox(8, Ui.label("Log", "section"));
        for (Journal each : Journal.values()) {
            title.getChildren().add(Ui.button(each.label(), "soft", () -> open(each)));
        }
        title.getChildren().addAll(Ui.spacer(), Ui.button("Refresh", "soft", () -> open(journal)));
        title.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(title, message, events);
        open(journal);
    }

    private void open(Journal chosen) {
        journal = chosen;
        message.info("");
        // Asked first: an event that leaves the outbox in between is then in MongoDB.
        tasks.run(() -> store.waitingEvents(chosen), waiting -> {
            if (waiting > 0) {
                message.info("On the way to the log: " + waiting + ". Refresh in a few seconds.");
            }
            tasks.run(() -> log.latest(chosen, SHOWN), latest -> show(chosen, latest), message::error);
        }, message::error);
    }

    private void show(Journal shown, List<LogEvent> latest) {
        if (shown != journal) {
            // Another part has been opened while this one was loading.
            return;
        }
        events.getChildren().setAll(latest.stream().map(LogView::row).toList());
        if (latest.isEmpty()) {
            events.getChildren().add(Ui.label("Nothing has been done yet.", "panel", "muted"));
        }
    }

    private static HBox row(LogEvent event) {
        Label text = Ui.label(event.text());
        text.setMinWidth(0);
        text.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label time = Ui.label(Ui.dateTime(event.at()), "muted");
        time.setMinWidth(USE_PREF_SIZE);
        HBox row = new HBox(12, Ui.label(event.title(), "event"), text, time);
        row.getStyleClass().addAll("panel", "person");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
