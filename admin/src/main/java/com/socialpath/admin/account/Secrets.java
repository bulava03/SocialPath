package com.socialpath.admin.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Random secrets, of which the database keeps only a hash. They are long and
 * random, unlike passwords, so a fast hash is enough.
 */
final class Secrets {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Secrets() {
    }

    static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String secret) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The hash of a one-time code however it was typed: the superadmin's
     * program hashes it in capitals and without the dashes it shows.
     * @param typed the code as typed
     * @return its hash
     */
    static String codeHash(String typed) {
        return hash(typed.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT));
    }
}
