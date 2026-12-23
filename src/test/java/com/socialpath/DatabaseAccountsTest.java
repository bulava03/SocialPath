package com.socialpath;

import com.mongodb.MongoException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.socialpath.log.Journal;
import com.socialpath.log.LogStore;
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

import java.util.List;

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
    void theSite_WorksWithItsData_ButOnlyReadsTheAdministrators() {
        accounts.site(PASSWORD);
        JdbcTemplate site = as(MySqlAccounts.SITE, PASSWORD);

        site.update("INSERT INTO publications (author_login, text, created_at) VALUES ('anna', 'Hi', NOW(6))");
        site.update("CALL delete_thread((SELECT id FROM publications))");
        site.update("DELETE FROM log_outbox");
        assertEquals(0, site.queryForObject("SELECT COUNT(*) FROM site_admins WHERE active", Integer.class));

        refused(site, "INSERT INTO site_admins (login, appointed_at) VALUES ('anna', NOW(6))",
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
    void theSuperadmin_ManagesAdministrators_AndNothingElse() {
        accounts.superadmin(PASSWORD);
        JdbcTemplate superadmin = as(MySqlAccounts.SUPERADMIN, PASSWORD);

        assertEquals("Anna", superadmin.queryForObject("SELECT first_name FROM users WHERE login = 'anna'", String.class));
        superadmin.update("INSERT INTO site_admins (login, appointed_at) VALUES ('anna', UTC_TIMESTAMP(6))");
        superadmin.update("UPDATE site_admins SET removed_at = UTC_TIMESTAMP(6) WHERE login = 'anna'");
        superadmin.update("INSERT INTO log_outbox (event_id, journal, happened_at, action, details) "
                + "VALUES ('1', 'SUPERADMIN_ACTIONS', UTC_TIMESTAMP(6), 'REMOVE_ADMIN', '{}')");

        refused(superadmin, "SELECT password FROM users", "SELECT email FROM users", "SELECT * FROM users",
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
                log.site("site-password");
                log.superadmin("superadmin-password");
            }
            try (MongoClient site = mongo(MySqlAccounts.SITE, "site-password", "log")) {
                LogStore store = new LogStore(site, "log");
                store.add(Journal.SUPERADMIN_ACTIONS, List.of(new Document("_id", "1").append("action", "APPOINT_ADMIN")));
                MongoCollection<Document> events = site.getDatabase("log").getCollection("superadmin_actions");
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
