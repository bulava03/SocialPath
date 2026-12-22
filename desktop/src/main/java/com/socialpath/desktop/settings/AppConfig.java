package com.socialpath.desktop.settings;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

/**
 * How the program is set up. It is not the user's concern: the server's
 * address is built in, and a developer can replace it with an environment variable.
 */
public final class AppConfig {

    /** The environment variable with another server's address. */
    static final String SERVER_VARIABLE = "SOCIALPATH_SERVER";
    private static final String FILE = "/com/socialpath/desktop/app.properties";

    private AppConfig() {
    }

    /**
     * The server to work with.
     * @return its address
     */
    public static ServerAddress server() {
        Properties builtIn = new Properties();
        try (InputStream file = AppConfig.class.getResourceAsStream(FILE)) {
            builtIn.load(file);
        } catch (IOException e) {
            throw new UncheckedIOException("The built-in settings could not be read", e);
        }
        return server(System.getenv(), builtIn);
    }

    static ServerAddress server(Map<String, String> environment, Properties builtIn) {
        String replaced = environment.get(SERVER_VARIABLE);
        return ServerAddress.parse(replaced == null || replaced.isBlank() ? builtIn.getProperty("server") : replaced);
    }

    /**
     * Where the program keeps its files: %APPDATA% on Windows, ~/.config elsewhere.
     * @return the folder, which may not exist yet
     */
    public static Path folder() {
        String appData = System.getenv("APPDATA");
        Path base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"), ".config");
        return base.resolve("SocialPath");
    }
}
