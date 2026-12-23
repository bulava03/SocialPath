package com.socialpath.setup;

/** The rule for the password of the superadmin's program. */
final class SuperadminPassword {

    private static final int SHORTEST = 16;

    private SuperadminPassword() {
    }

    /**
     * Checks the password. There is deliberately no default one.
     * @param given what the environment says, may be null
     * @return the password, or null when there is none, which closes the superadmin's accounts
     * @throws IllegalArgumentException when it is too short
     */
    static String of(String given) {
        if (given == null || given.isBlank()) {
            return null;
        }
        if (given.length() < SHORTEST) {
            throw new IllegalArgumentException("SUPERADMIN_PASSWORD must have at least " + SHORTEST + " characters");
        }
        return given;
    }
}
