package com.socialpath.admin;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * The whole application with real databases, whose schema is built from the
 * site's own migrations. The background tasks run only when a test calls them.
 */
@SpringBootTest(properties = {"app.log.shipping-delay=1d", "app.review.distribution-delay=1d", "app.review.cleaning-delay=1d",
    "app.log.database=log"})
@AutoConfigureMockMvc
@Import(DatabaseTest.Time.class)
abstract class DatabaseTest {

    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4").withUsername("root");
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    static {
        // Started once for all subclasses; Testcontainers removes them when the JVM exits.
        MYSQL.start();
        MONGO.start();
        Flyway.configure().dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("filesystem:../src/main/resources/db/migration", "classpath:schema").load().migrate();
    }

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected MovableClock clock;

    /** The real time, until a test moves it. */
    static class MovableClock extends Clock {

        private Duration ahead = Duration.ZERO;

        void move(Duration by) {
            ahead = ahead.plus(by);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(ahead);
        }
    }

    @TestConfiguration
    static class Time {

        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock();
        }
    }

    @DynamicPropertySource
    static void databases(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.mongodb.uri", MONGO::getConnectionString);
    }

    @BeforeEach
    void empty() {
        clock.ahead = Duration.ZERO;
        jdbc.update("DELETE FROM log_outbox");
        jdbc.update("DELETE FROM publications");
        jdbc.update("DELETE FROM deleted_files");
        jdbc.update("DELETE FROM users");
    }

    protected void user(String login) {
        jdbc.update("INSERT INTO users (login, password, first_name, last_name, email, phone) "
                + "VALUES (?, 'hash', 'Tester', ?, ?, '+12015550123')", login, login, login + "@example.com");
    }

    /**
     * Appoints someone as the superadmin's program does.
     * @param login their login
     * @param code the one-time code, in capitals and without dashes
     */
    protected void appoint(String login, String code) {
        jdbc.update("INSERT INTO site_admins (login, appointed_at) VALUES (?, UTC_TIMESTAMP(6)) "
                + "ON DUPLICATE KEY UPDATE appointed_at = UTC_TIMESTAMP(6)", login);
        jdbc.update("INSERT INTO admin_accounts (login, code_hash, code_expires_at) "
                + "VALUES (?, SHA2(?, 256), UTC_TIMESTAMP(6) + INTERVAL 1 DAY) "
                + "ON DUPLICATE KEY UPDATE password = NULL, code_hash = VALUES(code_hash), "
                + "code_expires_at = VALUES(code_expires_at)", login, code);
    }

    protected void remove(String login) {
        jdbc.update("UPDATE site_admins SET removed_at = UTC_TIMESTAMP(6) WHERE login = ?", login);
    }
}
