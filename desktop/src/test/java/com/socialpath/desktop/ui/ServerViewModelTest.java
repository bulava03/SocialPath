package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ServerUnavailableException;
import com.socialpath.desktop.settings.AppSettings;
import com.socialpath.desktop.settings.ServerAddress;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The test thread stands in for the JavaFX thread: it runs what the background hands back. */
class ServerViewModelTest {

    @TempDir
    private Path folder;

    private final BlockingQueue<Runnable> uiThread = new LinkedBlockingQueue<>();
    private final BackgroundTasks tasks = new BackgroundTasks(uiThread::add);
    private AppSettings settings;
    private RuntimeException refusal;
    private ServerViewModel model;

    @BeforeEach
    void setUp() {
        settings = new AppSettings(folder.resolve("settings.properties"));
        model = new ServerViewModel(settings, address -> {
            if (refusal != null) {
                throw refusal;
            }
        }, tasks);
    }

    @AfterEach
    void close() {
        tasks.close();
    }

    private void finishConnecting() throws InterruptedException {
        Runnable handedBack = uiThread.poll(5, TimeUnit.SECONDS);
        assertNotNull(handedBack, "nothing came back from the background");
        handedBack.run();
    }

    @Test
    void connect_ServerAnswers_SavesTheAddress() throws InterruptedException {
        model.addressProperty().set("social.example.com");

        model.connect();
        assertEquals(ServerViewModel.State.CONNECTING, model.stateProperty().get());
        finishConnecting();

        assertEquals(ServerViewModel.State.CONNECTED, model.stateProperty().get());
        assertEquals("https://social.example.com", settings.server().toString());
    }

    @Test
    void connect_NoServer_ShowsWhyAndSavesNothing() throws InterruptedException {
        refusal = new ServerUnavailableException("Could not connect to the server.");
        model.addressProperty().set("social.example.com");

        model.connect();
        finishConnecting();

        assertEquals(ServerViewModel.State.FAILED, model.stateProperty().get());
        assertEquals("Could not connect to the server.", model.messageProperty().get());
        assertEquals(ServerAddress.LOCAL, settings.server());
    }

    @Test
    void connect_UnusableAddress_FailsAtOnce() {
        model.addressProperty().set("not an address");

        model.connect();

        assertEquals(ServerViewModel.State.FAILED, model.stateProperty().get());
    }

    @Test
    void changingTheAddress_ClearsTheOldResult() {
        model.addressProperty().set("not an address");
        model.connect();

        model.addressProperty().set("social.example.com");

        assertEquals(ServerViewModel.State.IDLE, model.stateProperty().get());
        assertEquals("", model.messageProperty().get());
    }
}
