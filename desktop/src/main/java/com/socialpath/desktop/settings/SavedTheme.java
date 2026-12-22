package com.socialpath.desktop.settings;

import com.socialpath.desktop.model.Themes;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The colors last shown, so the next start begins in them and not in
 * Classic until the server answers. Without the file it begins in Classic.
 */
public class SavedTheme {

    private final Path file;
    private final JsonMapper json = JsonMapper.builder().build();

    public SavedTheme(Path file) {
        this.file = file;
    }

    /**
     * Reads the saved colors.
     * @return the colors, or null for Classic
     */
    public Themes.Palette load() {
        try {
            Themes.Palette saved = Files.exists(file) ? json.readValue(Files.readString(file), Themes.Palette.class) : null;
            return saved == null || saved.colors() == null ? null : saved;
        } catch (IOException | JacksonException e) {
            return null;
        }
    }

    /**
     * Saves the colors.
     * @param shown the colors, or null for Classic
     */
    public void save(Themes.Palette shown) {
        try {
            if (shown == null) {
                Files.deleteIfExists(file);
                return;
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, json.writeValueAsString(shown));
        } catch (IOException | JacksonException e) {
            System.getLogger(SavedTheme.class.getName())
                    .log(System.Logger.Level.WARNING, "The theme could not be saved", e);
        }
    }
}
