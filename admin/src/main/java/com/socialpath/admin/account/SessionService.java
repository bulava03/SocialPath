package com.socialpath.admin.account;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/** Administrators' sessions, in a table of their own that the site cannot reach. */
@Service
public class SessionService {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final Duration idle;
    private final Duration longest;

    /**
     * Creates the service.
     * @param jdbc the database
     * @param clock the time, in UTC
     * @param idle how long a session lives without a click
     * @param longest how long it lives at most
     */
    public SessionService(JdbcClient jdbc, Clock clock, @Value("${app.session.idle}") Duration idle,
                          @Value("${app.session.longest}") Duration longest) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.idle = idle;
        this.longest = longest;
    }

    /**
     * Opens a session.
     * @param login the administrator, already checked
     * @return the token for the browser
     */
    public String open(String login) {
        String token = Secrets.newToken();
        jdbc.sql("INSERT INTO admin_sessions (token_hash, login, created_at, last_seen_at) VALUES (?, ?, ?, ?)")
                .params(Secrets.hash(token), login, now(), now()).update();
        return token;
    }

    /**
     * Who a token belongs to, and extends the session. Whether they still are
     * an administrator is asked every time: a removed one is out at once.
     * @param token the token from the browser
     * @return the administrator, or empty when the session is over
     */
    public Optional<Admin> find(String token) {
        String hash = Secrets.hash(token);
        Optional<Admin> admin = jdbc.sql("""
                SELECT u.login, CONCAT_WS(' ', u.first_name, u.last_name) AS name
                FROM admin_sessions s JOIN site_admins a ON a.login = s.login JOIN users u ON u.login = s.login
                WHERE s.token_hash = ? AND a.active AND s.last_seen_at > ? AND s.created_at > ?
                """).params(hash, now().minus(idle), now().minus(longest)).query(Admin.class).optional();
        admin.ifPresent(found -> jdbc.sql("UPDATE admin_sessions SET last_seen_at = ? WHERE token_hash = ?")
                .params(now(), hash).update());
        return admin;
    }

    public void end(String token) {
        jdbc.sql("DELETE FROM admin_sessions WHERE token_hash = ?").param(Secrets.hash(token)).update();
    }

    /** Deletes the sessions that are over. */
    @Scheduled(fixedDelayString = "PT1H")
    public void removeExpired() {
        jdbc.sql("DELETE FROM admin_sessions WHERE last_seen_at <= ? OR created_at <= ?")
                .params(now().minus(idle), now().minus(longest)).update();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
