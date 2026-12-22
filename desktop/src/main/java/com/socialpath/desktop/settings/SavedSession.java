package com.socialpath.desktop.settings;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Base64;
import java.util.Optional;
import java.util.Properties;

/**
 * Keeps the session between starts, so the user stays signed in, as on the
 * site. A file that cannot be read or written only means signing in again.
 */
public class SavedSession {

    private static final String SERVER = "server";
    private static final String TOKEN = "token";

    private final Path file;
    private final TokenProtection protection;

    public SavedSession(Path file) {
        this(file, TokenProtection.ofSystem());
    }

    SavedSession(Path file, TokenProtection protection) {
        this.file = file;
        this.protection = protection;
    }

    /**
     * The saved token.
     * @param server the server it is for: it is never sent to another one
     * @return the token, if one is saved for this server
     */
    public synchronized Optional<String> token(ServerAddress server) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        Properties saved = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            saved.load(reader);
            if (!server.toString().equals(saved.getProperty(SERVER))) {
                return Optional.empty();
            }
            byte[] token = protection.unprotect(Base64.getDecoder().decode(saved.getProperty(TOKEN, "")));
            return Optional.of(new String(token, StandardCharsets.UTF_8)).filter(text -> !text.isEmpty());
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * Saves a token, or removes the saved one.
     * @param server the server it is for
     * @param token the token, or null when the user has signed out
     */
    public synchronized void save(ServerAddress server, String token) {
        try {
            if (token == null) {
                Files.deleteIfExists(file);
                return;
            }
            Properties saved = new Properties();
            saved.setProperty(SERVER, server.toString());
            saved.setProperty(TOKEN, Base64.getEncoder()
                    .encodeToString(protection.protect(token.getBytes(StandardCharsets.UTF_8))));
            write(saved);
        } catch (IOException | RuntimeException e) {
            System.getLogger(SavedSession.class.getName())
                    .log(System.Logger.Level.WARNING, "The session could not be saved", e);
        }
    }

    // Written aside and moved into place, so an interrupted write leaves the old file whole.
    private void write(Properties saved) throws IOException {
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        Files.deleteIfExists(fresh);
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(fresh, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        try (Writer writer = Files.newBufferedWriter(fresh)) {
            saved.store(writer, null);
        }
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
