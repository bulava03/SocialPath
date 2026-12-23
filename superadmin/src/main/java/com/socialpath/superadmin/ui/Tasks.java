package com.socialpath.superadmin.ui;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Runs work with the databases away from the JavaFX thread, so the window never freezes. */
class Tasks implements AutoCloseable {

    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * Starts the work and returns at once.
     * @param work what to do in the background
     * @param onSuccess receives the result on the JavaFX thread
     * @param onFailure receives the error on the JavaFX thread
     * @param <T> the type of the result
     */
    <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Exception> onFailure) {
        workers.execute(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Exception e) {
                Platform.runLater(() -> onFailure.accept(e));
            }
        });
    }

    @Override
    public void close() {
        workers.shutdownNow();
    }
}
