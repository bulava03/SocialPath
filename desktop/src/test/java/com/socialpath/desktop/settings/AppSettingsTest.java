package com.socialpath.desktop.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppSettingsTest {

    @TempDir
    private Path folder;

    @Test
    void firstStart_UsesTheLocalServer() {
        assertEquals(ServerAddress.LOCAL, new AppSettings(folder.resolve("settings.properties")).server());
    }

    @Test
    void savedServer_IsThereOnTheNextStart() {
        Path file = folder.resolve("new folder").resolve("settings.properties");
        ServerAddress address = ServerAddress.parse("https://social.example.com:8443");

        new AppSettings(file).saveServer(address);

        assertEquals(address, new AppSettings(file).server());
    }

    @Test
    void damagedFile_FallsBackToTheLocalServer() throws IOException {
        Path file = folder.resolve("settings.properties");
        for (String content : new String[] {"server=not an address", "server=\\uZZZZ"}) {
            Files.writeString(file, content);

            assertEquals(ServerAddress.LOCAL, new AppSettings(file).server(), content);
        }
    }
}
