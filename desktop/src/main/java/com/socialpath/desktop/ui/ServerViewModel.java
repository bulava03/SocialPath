package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ServerUnavailableException;
import com.socialpath.desktop.settings.AppSettings;
import com.socialpath.desktop.settings.ServerAddress;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.function.Consumer;

/** State and actions of the screen that chooses the server, apart from its looks. */
public class ServerViewModel {

    /** What the screen is showing. */
    public enum State {
        /** Waiting for an address. */
        IDLE,
        /** Checking the address. */
        CONNECTING,
        /** The server answered and is saved. */
        CONNECTED,
        /** The address cannot be used. */
        FAILED
    }

    private final AppSettings settings;
    private final Consumer<ServerAddress> check;
    private final BackgroundTasks tasks;
    private final StringProperty address = new SimpleStringProperty();
    private final ReadOnlyObjectWrapper<State> state = new ReadOnlyObjectWrapper<>(State.IDLE);
    private final ReadOnlyStringWrapper message = new ReadOnlyStringWrapper("");

    /**
     * Starts with the saved address.
     * @param settings where the address is kept
     * @param check throws when no SocialPath server answers at an address
     * @param tasks runs the check in the background
     */
    public ServerViewModel(AppSettings settings, Consumer<ServerAddress> check, BackgroundTasks tasks) {
        this.settings = settings;
        this.check = check;
        this.tasks = tasks;
        address.set(settings.server().toString());
        // An old result says nothing about a changed address.
        address.addListener((property, before, now) -> {
            if (state.get() != State.CONNECTING) {
                show(State.IDLE, "");
            }
        });
    }

    /** Checks the typed address and saves it when a server answers there. */
    public void connect() {
        if (state.get() == State.CONNECTING) {
            return;
        }
        ServerAddress server;
        try {
            server = ServerAddress.parse(address.get());
        } catch (IllegalArgumentException e) {
            show(State.FAILED, e.getMessage());
            return;
        }
        show(State.CONNECTING, "Connecting…");
        tasks.run(() -> {
            check.accept(server);
            settings.saveServer(server);
            return server;
        }, connected -> show(State.CONNECTED, "Connected to " + connected), this::fail);
    }

    private void fail(Exception error) {
        show(State.FAILED, error instanceof ServerUnavailableException
                ? error.getMessage() : "Something went wrong. Please try again.");
    }

    private void show(State newState, String text) {
        message.set(text);
        state.set(newState);
    }

    public StringProperty addressProperty() {
        return address;
    }

    public ReadOnlyObjectProperty<State> stateProperty() {
        return state.getReadOnlyProperty();
    }

    public ReadOnlyStringProperty messageProperty() {
        return message.getReadOnlyProperty();
    }
}
