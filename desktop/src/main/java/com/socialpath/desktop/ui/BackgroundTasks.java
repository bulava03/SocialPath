package com.socialpath.desktop.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Runs slow work, such as requests, away from the JavaFX thread, so the
 * window never freezes, and hands the outcome back to that thread.
 */
public class BackgroundTasks implements AutoCloseable {

    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final Executor uiThread;

    /**
     * Creates the runner.
     * @param uiThread runs what touches the interface: Platform::runLater
     */
    public BackgroundTasks(Executor uiThread) {
        this.uiThread = uiThread;
    }

    /**
     * Starts the work and returns at once.
     * @param work what to do in the background
     * @param onSuccess receives the result on the JavaFX thread
     * @param onFailure receives the error on the JavaFX thread
     * @param <T> the type of the result
     */
    public <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Exception> onFailure) {
        workers.execute(() -> {
            T result;
            try {
                result = work.call();
            } catch (Exception e) {
                uiThread.execute(() -> onFailure.accept(e));
                return;
            }
            uiThread.execute(() -> onSuccess.accept(result));
        });
    }

    /** Stops whatever is still running; called when the program closes. */
    @Override
    public void close() {
        workers.shutdownNow();
    }
}
