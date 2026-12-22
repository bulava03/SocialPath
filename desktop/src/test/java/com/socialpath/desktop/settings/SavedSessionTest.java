package com.socialpath.desktop.settings;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SavedSessionTest {

    private static final ServerAddress OTHER = ServerAddress.parse("https://other.example.com");

    @TempDir
    private Path folder;

    private Path file;
    private SavedSession session;

    @BeforeEach
    void setUp() {
        file = folder.resolve("new").resolve("session.properties");
        session = new SavedSession(file);
    }

    @Test
    void token_IsKeptForItsServerOnly() {
        assertEquals(Optional.empty(), session.token(ServerAddress.LOCAL));

        session.save(ServerAddress.LOCAL, "secret-token");

        assertEquals(Optional.of("secret-token"), new SavedSession(file).token(ServerAddress.LOCAL));
        assertEquals(Optional.empty(), session.token(OTHER));
    }

    @Test
    void token_IsNotReadableInTheFile() throws IOException {
        session.save(ServerAddress.LOCAL, "secret-token");

        assertFalse(Files.readString(file).contains("secret-token"));
    }

    @Test
    void signingOut_RemovesTheFile() {
        session.save(ServerAddress.LOCAL, "secret-token");
        session.save(ServerAddress.LOCAL, null);

        assertFalse(Files.exists(file));
    }

    @Test
    void damagedFile_MeansSigningInAgain() throws IOException {
        Files.createDirectories(file.getParent());
        for (String content : new String[] {"", "token=%%%", "server=http\\://localhost\\:8080\ntoken=AAAA"}) {
            Files.writeString(file, content);
            Optional<String> token = session.token(ServerAddress.LOCAL);
            assertFalse(token.isPresent() && token.get().length() > 3, content);
        }
    }
}
