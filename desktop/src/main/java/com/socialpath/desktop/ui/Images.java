package com.socialpath.desktop.ui;

import javafx.scene.image.Image;

import java.lang.ref.SoftReference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Pictures from the server. Files never change under the same id, so a
 * loaded picture is kept while there is memory for it.
 */
class Images {

    /** Feeds are about this wide; larger photos would only waste memory. */
    private static final int PHOTO_SIZE = 1400;
    private static final int THUMBNAIL_SIZE = 320;
    private static final int WINDOW_SIZE = 2560;
    private static final int KEPT = 300;
    private static final int AT_ONCE = 6;

    private final BiFunction<String, Boolean, byte[]> download;
    private final BackgroundTasks tasks;
    private final Semaphore turns = new Semaphore(AT_ONCE);
    /** Used on the JavaFX thread only. */
    private final Map<String, SoftReference<Image>> loaded = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SoftReference<Image>> eldest) {
            return size() > KEPT;
        }
    };

    Images(BiFunction<String, Boolean, byte[]> download, BackgroundTasks tasks) {
        this.download = download;
        this.tasks = tasks;
    }

    /**
     * Gets a picture, at once when it is already loaded.
     * @param id its file id
     * @param thumbnail whether a small one is enough
     * @param onLoaded receives it on the JavaFX thread; not called when it cannot be loaded
     */
    void load(String id, boolean thumbnail, Consumer<Image> onLoaded) {
        load(id, thumbnail, thumbnail ? THUMBNAIL_SIZE : PHOTO_SIZE, onLoaded);
    }

    /**
     * Gets a picture large enough for the whole window.
     * @param id its file id
     * @param onLoaded receives it on the JavaFX thread; not called when it cannot be loaded
     */
    void loadFull(String id, Consumer<Image> onLoaded) {
        load(id, false, WINDOW_SIZE, onLoaded);
    }

    private void load(String id, boolean thumbnail, int size, Consumer<Image> onLoaded) {
        String key = size + ":" + id;
        SoftReference<Image> kept = loaded.get(key);
        Image image = kept == null ? null : kept.get();
        if (image != null) {
            onLoaded.accept(image);
            return;
        }
        tasks.run(() -> {
            turns.acquire();
            try {
                return ImageDecoder.decode(download.apply(id, thumbnail), size);
            } finally {
                turns.release();
            }
        }, fresh -> {
            loaded.put(key, new SoftReference<>(fresh));
            onLoaded.accept(fresh);
        }, error -> System.getLogger(Images.class.getName())
                .log(System.Logger.Level.DEBUG, "Picture " + id + " was not loaded", error));
    }
}
