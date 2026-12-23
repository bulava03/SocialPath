package com.socialpath.admin.account;

import com.socialpath.admin.log.ActionLog;
import org.bson.Document;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Administrators' passwords. They are chosen here, with a one-time code from
 * the superadmin's program, and are not the passwords of the site.
 */
@Service
public class AccountService {

    static final int SHORTEST_PASSWORD = 12;
    /** BCrypt takes no more. */
    static final int LONGEST_PASSWORD = 72;
    static final int ATTEMPTS = 5;
    static final Duration LOCK = Duration.ofMinutes(15);

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final ActionLog log;
    private final Clock clock;
    private final String nobodysPassword;

    private record Stored(String login, String password) {
    }

    public AccountService(JdbcClient jdbc, PasswordEncoder encoder, ActionLog log, Clock clock) {
        this.jdbc = jdbc;
        this.log = log;
        this.encoder = encoder;
        this.clock = clock;
        this.nobodysPassword = encoder.encode(Secrets.newToken());
    }

    /**
     * Checks a login and a password. After five wrong passwords in a row the
     * account waits a quarter of an hour, and even the right one is refused.
     * @param login the login
     * @param password the password
     * @return the login as it is stored, or empty; why is deliberately not told
     */
    @Transactional
    public Optional<String> check(String login, String password) {
        Optional<Stored> account = jdbc.sql("""
                SELECT c.login, c.password FROM admin_accounts c JOIN site_admins a ON a.login = c.login
                WHERE c.login = ? AND a.active AND c.password IS NOT NULL
                  AND (c.locked_until IS NULL OR c.locked_until <= ?)
                FOR UPDATE OF c
                """).params(login, now()).query(Stored.class).optional();
        // Takes as long for a login nobody has, so the time gives nothing away.
        boolean right = encoder.matches(password, account.map(Stored::password).orElse(nobodysPassword));
        if (account.isEmpty()) {
            return Optional.empty();
        }
        String stored = account.get().login();
        if (right) {
            jdbc.sql("UPDATE admin_accounts SET failed_attempts = 0, locked_until = NULL WHERE login = ?")
                    .param(stored).update();
            log.action(stored, "SIGN_IN", new Document());
            return Optional.of(stored);
        }
        // MySQL assigns from left to right: the lock sees the old number.
        jdbc.sql("""
                UPDATE admin_accounts SET locked_until = IF(failed_attempts + 1 >= ?, ?, NULL),
                    failed_attempts = IF(failed_attempts + 1 >= ?, 0, failed_attempts + 1)
                WHERE login = ?
                """).params(ATTEMPTS, now().plus(LOCK), ATTEMPTS, stored).update();
        return Optional.empty();
    }

    /**
     * Sets the password of an administrator who has a one-time code. The code
     * works once, and older sessions end.
     * @param login the login
     * @param code the code from the superadmin's program
     * @param password the new password
     * @return the login as it is stored, or empty when the code is wrong or has expired
     * @throws IllegalArgumentException when the password does not suit
     */
    @Transactional
    public Optional<String> choosePassword(String login, String code, String password) {
        if (password.length() < SHORTEST_PASSWORD) {
            throw new IllegalArgumentException("The password must have at least " + SHORTEST_PASSWORD + " characters.");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > LONGEST_PASSWORD) {
            throw new IllegalArgumentException("The password is too long.");
        }
        int changed = jdbc.sql("""
                UPDATE admin_accounts c JOIN site_admins a ON a.login = c.login
                SET c.password = ?, c.code_hash = NULL, c.code_expires_at = NULL, c.failed_attempts = 0, c.locked_until = NULL
                WHERE c.login = ? AND a.active AND c.code_hash = ? AND c.code_expires_at > ?
                """).params(encoder.encode(password), login, Secrets.codeHash(code), now()).update();
        if (changed == 0) {
            return Optional.empty();
        }
        jdbc.sql("DELETE FROM admin_sessions WHERE login = ?").param(login).update();
        String stored = jdbc.sql("SELECT login FROM admin_accounts WHERE login = ?").param(login).query(String.class)
                .single();
        log.action(stored, "CHOOSE_PASSWORD", new Document());
        return Optional.of(stored);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
