package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Themes;
import com.socialpath.desktop.settings.SavedTheme;
import javafx.scene.image.Image;

import java.util.function.BooleanSupplier;

/** Keeps the window in the theme of whoever is signed in; Classic while nobody is. */
class ThemeKeeper {

    private final ThemePainter painter;
    private final BackgroundTasks tasks;
    private final SavedTheme saved;
    private final BooleanSupplier device;
    private Session session;
    private Themes themes;
    private boolean deviceIsDark;

    ThemeKeeper(ThemePainter painter, BackgroundTasks tasks, SavedTheme saved, BooleanSupplier device) {
        this.device = device;
        this.saved = saved;
        this.painter = painter;
        this.tasks = tasks;
    }

    /** Shows the colors of the last time, while the server is being asked. */
    void beginAsBefore() {
        painter.show(saved.load(), null);
    }

    /**
     * Starts with a signed-in user's theme.
     * @param signedIn the session, for the background photo
     * @param chosen the user's themes, or null when they could not be loaded
     * @param dark how the computer is set
     */
    void begin(Session signedIn, Themes chosen, boolean dark) {
        deviceIsDark = dark;
        session = signedIn;
        signedIn.setThemes(this);
        if (chosen != null) {
            show(chosen);
        }
    }

    /** Back to Classic: the user has signed out. */
    void end() {
        session = null;
        themes = null;
        saved.save(null);
        painter.show(null, null);
    }

    Themes themes() {
        return themes;
    }

    /**
     * Shows a saved choice.
     * @param chosen the themes as they are now
     */
    void show(Themes chosen) {
        themes = chosen;
        paintChosen();
        followDevice();
    }

    /** Shows the saved choice again, after others have been tried. */
    void restore() {
        if (themes != null) {
            paintChosen();
        }
    }

    /** Looks how the computer is set now; the window calls this whenever it comes to the front. */
    void followDevice() {
        if (themes == null || !themes.followDevice()) {
            return;
        }
        tasks.run(device::getAsBoolean, dark -> {
            if (dark != deviceIsDark) {
                deviceIsDark = dark;
                restore();
            }
        }, error -> { });
    }

    /**
     * Shows colors that are not saved.
     * @param palette the colors
     * @param photo a photo that is not uploaded yet, or null
     */
    void preview(Themes.Palette palette, Image photo) {
        paint(palette, photo);
    }

    private void paintChosen() {
        saved.save(themes.shown(deviceIsDark));
        paint(themes.shown(deviceIsDark), null);
    }

    private void paint(Themes.Palette palette, Image photo) {
        painter.show(palette, photo);
        if (photo == null && palette != null && palette.photoId() != null) {
            Session current = session;
            session.images().loadFull(palette.photoId(), loaded -> {
                if (session == current) {
                    painter.showPhoto(palette, loaded);
                }
            });
        }
    }
}
