package com.socialpath;

import com.mongodb.MongoException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.socialpath.setup.MongoAccounts;
import com.socialpath.setup.MySqlAccounts;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What the accounts of the site and of the superadmin's program can and, more
 * to the point, cannot do. This is what keeps the list of administrators out
 * of the site's reach.
 */
class DatabaseAccountsTest extends MigrationTest {

    private static final String PASSWORD = "it's a \"long\" password";
    private static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:8.0")
            .withEnv("MONGO_INITDB_ROOT_USERNAME", "root").withEnv("MONGO_INITDB_ROOT_PASSWORD", "root")
            // The first start only creates the owner.
            .withExposedPorts(27017).waitingFor(Wait.forLogMessage(".*Waiting for connections.*", 2));

    private MySqlAccounts accounts;
    private String database;

    @BeforeEach
    void setUp() {
        migrateTo("latest");
        database = jdbc.queryForObject("SELECT DATABASE()", String.class);
        accounts = new MySqlAccounts(jdbc, database);
        jdbc.update("INSERT INTO users (login, password, first_name, email, phone) "
                + "VALUES ('anna', 'hash', 'Anna', 'anna@example.com', '+12015550123')");
    }

    private JdbcTemplate as(String account, String password) {
        return new JdbcTemplate(new DriverManagerDataSource("jdbc:mysql://" + MySqlRepositoryTest.MYSQL.getHost() + ":"
                + MySqlRepositoryTest.MYSQL.getMappedPort(3306) + "/" + database, account, password));
    }

    private static void refused(JdbcTemplate who, String... statements) {
        for (String sql : statements) {
            assertThrows(DataAccessException.class, () -> who.execute(sql), sql);
        }
    }

    @Test
    void theSite_WorksWithItsData_ButKnowsNothingOfTheAdministrators() {
        accounts.site(PASSWORD);
        // As an earlier version of the setup left it.
        jdbc.execute("GRANT SELECT ON site_admins TO " + MySqlAccounts.SITE);
        accounts.site(PASSWORD);
        JdbcTemplate site = as(MySqlAccounts.SITE, PASSWORD);

        site.update("INSERT INTO publications (author_login, text, created_at) VALUES ('anna', 'Hi', NOW(6))");
        site.update("INSERT INTO reports (kind, publication_id, user_login, reporter_login, reason, created_at) "
                + "SELECT 'PUBLICATION', id, 'anna', 'anna', 'SPAM', NOW(6) FROM publications");
        site.update("INSERT INTO publication_reactions (publication_id, user_login, kind) "
                + "SELECT id, 'anna', 'LIKE' FROM publications");
        site.update("CALL forget_reactions(NOW(6))");
        site.update("CALL delete_thread((SELECT id FROM publications))");
        refused(site, "SELECT * FROM deleted_publication_reactions", "SELECT * FROM site_admins", "SELECT * FROM admin_accounts", "SELECT * FROM admin_sessions",
                "SELECT * FROM log_outbox", "SELECT * FROM review_tasks", "SELECT * FROM deleted_publications", "CALL restore_thread(1)", "SELECT task_id FROM reports",
                "SELECT admin_login FROM decisions", "UPDATE decisions SET lifted_at = NOW(6)", "DELETE FROM decisions",
                "SELECT assignee_login FROM appeals", "UPDATE appeals SET status = 'OVERTURNED'",
                "INSERT INTO notifications (user_login, kind, created_at) VALUES ('anna', 'BLOCKED', NOW(6))",
                "DELETE FROM notifications", "DELETE FROM reports", "UPDATE reports SET reason = 'SPAM'", "UPDATE reports SET outcome = NULL", "DELETE FROM log_outbox",
                "INSERT INTO admin_accounts (login, password) VALUES ('anna', 'hash')",
                "INSERT INTO site_admins (login, appointed_at) VALUES ('anna', NOW(6))",
                "UPDATE site_admins SET removed_at = NULL",
                "DELETE FROM site_admins",
                "TRUNCATE site_admins",
                "DROP TABLE site_admins",
                "ALTER TABLE site_admins DROP COLUMN removed_at",
                "CREATE TABLE another (id INT)",
                "CREATE USER intruder",
                "GRANT INSERT ON site_admins TO " + MySqlAccounts.SITE,
                "SELECT * FROM mysql.user");
    }

    @Test
    void theAdministratorsServer_AppointsNobody_AndSeesNoPasswordsOfUsers() {
        accounts.admin(PASSWORD);
        JdbcTemplate admin = as(MySqlAccounts.ADMIN, PASSWORD);
        jdbc.update("INSERT INTO site_admins (login, appointed_at) VALUES ('anna', UTC_TIMESTAMP(6))");
        jdbc.update("INSERT INTO admin_accounts (login) VALUES ('anna')");

        admin.update("UPDATE admin_accounts SET password = 'hash', code_hash = NULL WHERE login = 'anna'");
        admin.update("INSERT INTO admin_sessions (token_hash, login, created_at, last_seen_at) "
                + "VALUES ('1', 'anna', NOW(6), NOW(6))");
        admin.update("DELETE FROM log_outbox");
        assertEquals("Anna", admin.queryForObject("SELECT first_name FROM users JOIN site_admins USING (login)",
                String.class));

        refused(admin, "INSERT INTO site_admins (login, appointed_at) VALUES ('anna', NOW(6))",
                "UPDATE site_admins SET removed_at = NULL", "DELETE FROM site_admins",
                "INSERT INTO admin_accounts (login) VALUES ('anna')", "DELETE FROM admin_accounts",
                "SELECT password FROM users", "SELECT email FROM users", "UPDATE users SET password = 'x'",
                "SELECT * FROM user_sessions",
                "UPDATE publications SET text = 'x'", "DELETE FROM reports", "DELETE FROM decisions",
                "UPDATE decisions SET post_text = 'x'", "UPDATE reports SET comment = 'x'",
                "DELETE FROM publications", "INSERT INTO publications (author_login, created_at) VALUES ('anna', NOW(6))",
                "UPDATE deleted_publications SET text = 'x'",
                "UPDATE decisions SET admin_login = NULL", "UPDATE appeals SET text = 'x'", "CREATE TABLE another (id INT)");
    }

    @Test
    void theSuperadmin_ManagesAdministrators_AndNothingElse() {
        accounts.superadmin(PASSWORD);
        JdbcTemplate superadmin = as(MySqlAccounts.SUPERADMIN, PASSWORD);

        assertEquals("Anna", superadmin.queryForObject("SELECT first_name FROM users WHERE login = 'anna'", String.class));
        superadmin.update("INSERT INTO site_admins (login, appointed_at) VALUES ('anna', UTC_TIMESTAMP(6))");
        superadmin.update("UPDATE site_admins SET removed_at = UTC_TIMESTAMP(6) WHERE login = 'anna'");
        superadmin.update("INSERT INTO log_outbox (event_id, journal, happened_at, action, details) "
                + "VALUES ('1', 'SUPERADMIN_ACTIONS', UTC_TIMESTAMP(6), 'REMOVE_ADMIN', '{}')");

        superadmin.update("INSERT IGNORE INTO admin_accounts (login) VALUES ('anna')");
        superadmin.update("UPDATE admin_accounts SET password = NULL, code_hash = 'c', code_expires_at = NOW(6) "
                + "WHERE login = 'anna'");
        superadmin.update("DELETE FROM admin_sessions WHERE login = 'anna'");

        refused(superadmin, "SELECT password FROM admin_accounts", "SELECT code_hash FROM admin_accounts",
                "INSERT INTO admin_accounts (login, password) VALUES ('anna', 'hash')", "SELECT * FROM admin_sessions",
                "SELECT password FROM users", "SELECT email FROM users", "SELECT * FROM users",
                "SELECT post_text FROM decisions", "UPDATE decisions SET overturned_by = NULL", "SELECT text FROM appeals",
                "UPDATE users SET first_name = 'Eve'", "DELETE FROM users", "SELECT * FROM publications",
                "DELETE FROM site_admins", "DELETE FROM log_outbox", "UPDATE log_outbox SET actor = 'anna'");
    }

    @Test
    void settingUpAgain_ChangesThePassword_OrClosesTheAccount() {
        accounts.superadmin(PASSWORD);
        accounts.superadmin("another long password");
        assertThrows(DataAccessException.class, () -> as(MySqlAccounts.SUPERADMIN, PASSWORD).execute("DO 1"));
        as(MySqlAccounts.SUPERADMIN, "another long password").execute("DO 1");

        accounts.superadmin(null);
        assertThrows(DataAccessException.class,
                () -> as(MySqlAccounts.SUPERADMIN, "another long password").execute("DO 1"));
    }

    @Test
    void guessingThePassword_LocksTheAccount_UntilTheNextSetup() {
        accounts.superadmin(PASSWORD);
        for (int i = 0; i < 5; i++) {
            assertThrows(DataAccessException.class, () -> as(MySqlAccounts.SUPERADMIN, "guess").execute("DO 1"));
        }
        assertThrows(DataAccessException.class, () -> as(MySqlAccounts.SUPERADMIN, PASSWORD).execute("DO 1"));

        accounts.superadmin(PASSWORD);
        as(MySqlAccounts.SUPERADMIN, PASSWORD).execute("DO 1");
    }

    private static MongoClient mongo(String login, String password, String database) {
        return MongoClients.create("mongodb://" + login + ":" + password + "@" + MONGO.getHost() + ":"
                + MONGO.getMappedPort(27017) + "/?authSource=" + database);
    }

    @Test
    void theLog_IsOnlyAddedTo() {
        MONGO.start();
        try (MongoClient owner = mongo("root", "root", "admin")) {
            MongoAccounts log = new MongoAccounts(owner, "log");
            for (int i = 0; i < 2; i++) {
                log.admin("admin-password");
                log.superadmin("superadmin-password");
            }
            try (MongoClient admin = mongo(MySqlAccounts.ADMIN, "admin-password", "log")) {
                MongoCollection<Document> events = admin.getDatabase("log").getCollection("superadmin_actions");
                events.createIndex(new Document("at", -1));
                events.insertOne(new Document("_id", "1").append("action", "APPOINT_ADMIN"));
                assertThrows(MongoException.class, () -> events.deleteMany(new Document()));
                assertThrows(MongoException.class,
                        () -> events.updateMany(new Document(), new Document("$set", new Document("action", "NOTHING"))));
                assertThrows(MongoException.class, events::drop);
            }
            try (MongoClient superadmin = mongo(MySqlAccounts.SUPERADMIN, "superadmin-password", "log")) {
                MongoCollection<Document> events = superadmin.getDatabase("log").getCollection("superadmin_actions");
                assertEquals(1, events.countDocuments());
                assertThrows(MongoException.class, () -> events.insertOne(new Document("action", "NOTHING")));
            }
            log.superadmin(null);
            try (MongoClient superadmin = mongo(MySqlAccounts.SUPERADMIN, "superadmin-password", "log")) {
                assertThrows(MongoException.class,
                        () -> superadmin.getDatabase("log").getCollection("superadmin_actions").countDocuments());
            }
        } finally {
            MONGO.stop();
        }
    }
}
