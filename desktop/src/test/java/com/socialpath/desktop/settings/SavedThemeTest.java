package com.socialpath.desktop.settings;

import com.socialpath.desktop.model.Themes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SavedThemeTest {

    @TempDir
    private Path folder;

    @Test
    void theColors_AreThereNextTime_UntilClassicIsChosen() {
        SavedTheme saved = new SavedTheme(folder.resolve("SocialPath/theme.json"));
        Themes.Palette dark = new Themes.Palette(true, Map.of("brand", "#f0943c"), 16, true, null, 0, 0.7);
        assertNull(saved.load());

        saved.save(dark);
        assertEquals(dark, saved.load());

        saved.save(null);
        assertNull(saved.load());
    }

    @Test
    void aDamagedFile_IsClassic() throws IOException {
        Path file = folder.resolve("theme.json");
        for (String text : new String[] {"{", "null", "{}", ""}) {
            Files.writeString(file, text);
            assertNull(new SavedTheme(file).load());
        }
    }
}
