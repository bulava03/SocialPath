package com.socialpath.desktop.settings;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Settings kept between starts in a small file in the user's profile. */
public class AppSettings {

    private static final String SERVER = "server";

    private final Path file;

    public AppSettings(Path file) {
        this.file = file;
    }

    /**
     * Where the settings are kept: %APPDATA% on Windows, ~/.config elsewhere.
     * @return the file, which may not exist yet
     */
    public static Path defaultFile() {
        String appData = System.getenv("APPDATA");
        Path base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"), ".config");
        return base.resolve("SocialPath").resolve("settings.properties");
    }

    /**
     * Whether a server was chosen before.
     * @return false on the first start
     */
    public boolean hasServer() {
        try {
            return load().getProperty(SERVER) != null;
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * The saved server.
     * @return its address, or the local server when none is saved or the file cannot be used
     */
    public ServerAddress server() {
        try {
            String saved = load().getProperty(SERVER);
            return saved == null ? ServerAddress.LOCAL : ServerAddress.parse(saved);
        } catch (IOException | IllegalArgumentException e) {
            return ServerAddress.LOCAL;
        }
    }

    /**
     * Saves the server for the next start.
     * @param address its address
     */
    public void saveServer(ServerAddress address) {
        try {
            Properties properties = new Properties();
            properties.setProperty(SERVER, address.toString());
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                properties.store(writer, null);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("The settings could not be saved", e);
        }
    }

    private Properties load() throws IOException {
        Properties properties = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            }
        }
        return properties;
    }
}
