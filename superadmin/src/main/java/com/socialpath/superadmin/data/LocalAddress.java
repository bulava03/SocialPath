package com.socialpath.superadmin.data;

import java.util.Set;

/**
 * Where a database is: always on this computer. The databases of a server
 * are not open to the network; they are reached through an SSH tunnel, whose
 * end is here as well. So the password never leaves the computer unprotected.
 * @param host the host, this computer
 * @param port the port
 */
public record LocalAddress(String host, int port) {

    private static final Set<String> THIS_COMPUTER = Set.of("127.0.0.1", "localhost");

    /**
     * Reads an address from the environment.
     * @param variable the environment variable
     * @param usual the address when it is not set
     * @return the address
     */
    public static LocalAddress of(String variable, String usual) {
        String given = System.getenv(variable);
        return parse(given == null || given.isBlank() ? usual : given.strip());
    }

    /**
     * Reads an address.
     * @param text host:port
     * @return the address
     * @throws IllegalArgumentException when it is not one, or is another computer's
     */
    public static LocalAddress parse(String text) {
        int colon = text.lastIndexOf(':');
        String host = colon < 0 ? text : text.substring(0, colon);
        if (!THIS_COMPUTER.contains(host)) {
            throw new IllegalArgumentException("Only databases on this computer can be used, not on " + host
                    + ": open an SSH tunnel to the server");
        }
        try {
            return new LocalAddress(host, Integer.parseInt(text.substring(colon + 1)));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a port: " + text, e);
        }
    }

    @Override
    public String toString() {
        return host + ":" + port;
    }
}
