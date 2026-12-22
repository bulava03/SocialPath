package com.socialpath.desktop.settings;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

/**
 * Where the SocialPath server is. Passwords travel to it, so plain http is
 * accepted only for this computer.
 * @param uri scheme, host and port, nothing after them
 */
public record ServerAddress(URI uri) {

    private static final Set<String> THIS_COMPUTER = Set.of("localhost", "127.0.0.1", "[::1]");
    private static final String INVALID = "Enter an address like https://socialpath.example.com";

    /** The server started by docker compose on this computer. Below the constants parse needs. */
    public static final ServerAddress LOCAL = parse("http://localhost:8080");

    /**
     * Reads a typed address. Without a scheme it is http for this computer
     * and https for any other.
     * @param typed what the user typed
     * @return the address
     * @throws IllegalArgumentException when it cannot be used, with a message for the user
     */
    public static ServerAddress parse(String typed) {
        URI uri = toUri(withScheme(typed == null ? "" : typed.strip()));
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException(INVALID);
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        requireSafe(scheme, host);
        return new ServerAddress(toUri(scheme + "://" + host + (uri.getPort() < 0 ? "" : ":" + uri.getPort())));
    }

    private static String withScheme(String input) {
        if (input.contains("://")) {
            return input;
        }
        String host = toUri("https://" + input).getHost();
        return (isThisComputer(host) ? "http://" : "https://") + input;
    }

    private static void requireSafe(String scheme, String host) {
        if (scheme.equals("https") || scheme.equals("http") && isThisComputer(host)) {
            return;
        }
        throw new IllegalArgumentException(scheme.equals("http")
                ? "This server needs an https:// address to keep your password safe." : INVALID);
    }

    private static boolean isThisComputer(String host) {
        return host != null && THIS_COMPUTER.contains(host.toLowerCase(Locale.ROOT));
    }

    private static URI toUri(String text) {
        try {
            return new URI(text);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(INVALID, e);
        }
    }

    /**
     * The full address of a path on the server.
     * @param path an encoded path starting with /
     * @return the address
     */
    public URI resolve(String path) {
        return uri.resolve(path);
    }

    @Override
    public String toString() {
        return uri.toString();
    }
}
