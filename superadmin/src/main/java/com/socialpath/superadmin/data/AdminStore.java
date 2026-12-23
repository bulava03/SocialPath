package com.socialpath.superadmin.data;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

/**
 * The list of administrators in the site's database. Every change is written
 * to the log in the same transaction (log_outbox, from where the admin
 * server takes it to MongoDB), so there is no change without a trace.
 */
public class AdminStore {

    /** The program's account; on the server DatabaseSetup creates it and says what it may do. */
    static final String ACCOUNT = "superadmin";
    private static final int WRONG_PASSWORD = 1045;
    private static final int LOCKED = 3955;

    private final String url;
    private final Properties login = new Properties();

    /**
     * Creates the store; it connects anew for every operation.
     * @param address where MySQL is
     * @param password the superadmin's password
     */
    public AdminStore(LocalAddress address, String password) {
        this.url = "jdbc:mysql://" + address + "/socialpath";
        login.setProperty("user", ACCOUNT);
        login.setProperty("password", password);
        login.setProperty("connectTimeout", "5000");
        login.setProperty("socketTimeout", "20000");
        // The password is never sent over an open line, not even inside this computer.
        login.setProperty("sslMode", "REQUIRED");
    }

    /**
     * Work with an open connection.
     * @param <T> the type of its result
     */
    @FunctionalInterface
    private interface Work<T> {

        T with(Connection connection) throws SQLException;
    }

    private <T> T run(Work<T> work) {
        try (Connection connection = DriverManager.getConnection(url, login)) {
            // An unfinished transaction is rolled back when the connection closes.
            connection.setAutoCommit(false);
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            T result = work.with(connection);
            connection.commit();
            return result;
        } catch (SQLException e) {
            throw explained(e);
        }
    }

    private static StoreException explained(SQLException e) {
        if (e.getErrorCode() == WRONG_PASSWORD) {
            return new StoreException("The password is wrong.", e);
        }
        if (e.getErrorCode() == LOCKED) {
            return new StoreException("Too many wrong passwords: the account is locked for a day. "
                    + "Running the setup on the server unlocks it at once.", e);
        }
        if (e.getSQLState() != null && e.getSQLState().startsWith("08")) {
            return new StoreException("The database does not answer. Is the server running, and the SSH tunnel open?", e);
        }
        return new StoreException("The database refused: " + e.getMessage(), e);
    }

    /**
     * Everyone who is or has been an administrator.
     * @return the active ones first, each group by name
     */
    public List<Admin> all() {
        return run(connection -> {
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT u.login, u.first_name, u.last_name, a.active, a.appointed_at, a.removed_at,
                        COALESCE(c.has_password, FALSE) AS has_password, COUNT(DISTINCT d.id) AS decisions,
                        COUNT(DISTINCT p.decision_id) AS appealed,
                        COUNT(DISTINCT IF(d.overturned_by IS NULL, NULL, d.id)) AS mistaken
                    FROM site_admins a JOIN users u ON u.login = a.login
                    LEFT JOIN admin_accounts c ON c.login = a.login
                    LEFT JOIN decisions d ON d.admin_login = a.login
                    LEFT JOIN appeals p ON p.decision_id = d.id
                    GROUP BY u.login, u.first_name, u.last_name, a.active, a.appointed_at, a.removed_at, c.has_password
                    ORDER BY a.active DESC, u.first_name, u.last_name, u.login
                    """); ResultSet row = query.executeQuery()) {
                List<Admin> admins = new ArrayList<>();
                while (row.next()) {
                    admins.add(new Admin(person(row), row.getBoolean("active"), instant(row, "appointed_at"),
                            instant(row, "removed_at"), row.getBoolean("has_password"), row.getInt("decisions"),
                            row.getInt("appealed"), row.getInt("mistaken")));
                }
                return admins;
            }
        });
    }

    /**
     * Finds a user by their whole login.
     * @param wanted the login
     * @return the user, or empty when nobody has it or the registration is not finished
     */
    public Optional<Person> find(String wanted) {
        return run(connection -> find(connection, wanted));
    }

    private static Optional<Person> find(Connection connection, String wanted) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT login, first_name, last_name FROM users WHERE login = ? AND pending_since IS NULL")) {
            query.setString(1, wanted);
            try (ResultSet row = query.executeQuery()) {
                return row.next() ? Optional.of(person(row)) : Optional.empty();
            }
        }
    }

    /**
     * Makes a user an administrator, for the first time or again.
     * @param wanted their login
     * @return the code they choose their password with
     * @throws StoreException when they are one already or do not exist
     */
    public OneTimeCode appoint(String wanted) {
        return run(connection -> {
            Person person = require(connection, wanted);
            // Neither statement touches an active administrator, so two clicks are not two events.
            int changed = update(connection, """
                    INSERT IGNORE INTO site_admins (login, appointed_at) VALUES (?, UTC_TIMESTAMP(6))
                    """, person.login());
            if (changed == 0) {
                // Later than the removal even if the clock has been set back since.
                changed = update(connection, """
                        UPDATE site_admins
                        SET appointed_at = GREATEST(UTC_TIMESTAMP(6), removed_at + INTERVAL 1 MICROSECOND)
                        WHERE login = ? AND NOT active
                        """, person.login());
            }
            if (changed == 0) {
                throw new StoreException(person.name() + " is an administrator already.");
            }
            log(connection, LogEvent.Action.APPOINT_ADMIN, person);
            return giveCode(connection, person);
        });
    }

    /**
     * Gives an administrator a new code when the old one has expired or the
     * password is forgotten. It cancels the password and signs them out.
     * @param wanted their login
     * @return the code
     * @throws StoreException when they are not an administrator
     */
    public OneTimeCode newCode(String wanted) {
        return run(connection -> {
            Person person = require(connection, wanted);
            // Changes nothing, but holds the row, so they are not removed meanwhile.
            if (update(connection, "UPDATE site_admins SET appointed_at = appointed_at WHERE login = ? AND active",
                    person.login()) == 0) {
                throw new StoreException(person.name() + " is not an administrator.");
            }
            log(connection, LogEvent.Action.NEW_CODE, person);
            return giveCode(connection, person);
        });
    }

    private static OneTimeCode giveCode(Connection connection, Person person) throws SQLException {
        OneTimeCode code = OneTimeCode.random();
        update(connection, "INSERT IGNORE INTO admin_accounts (login) VALUES (?)", person.login());
        try (PreparedStatement update = connection.prepareStatement("""
                UPDATE admin_accounts SET password = NULL, failed_attempts = 0, locked_until = NULL,
                    code_hash = ?, code_expires_at = UTC_TIMESTAMP(6) + INTERVAL 1 DAY
                WHERE login = ?
                """)) {
            update.setString(1, code.hash());
            update.setString(2, person.login());
            update.executeUpdate();
        }
        update(connection, "DELETE FROM admin_sessions WHERE login = ?", person.login());
        return code;
    }

    private static Person require(Connection connection, String wanted) throws SQLException {
        return find(connection, wanted).orElseThrow(() -> new StoreException("There is no such user."));
    }

    /**
     * Takes the rights away; the admin server notices at the person's next click.
     * @param wanted their login
     * @throws StoreException when they are not an administrator
     */
    public void remove(String wanted) {
        run(connection -> {
            Person person = require(connection, wanted);
            int changed = update(connection, """
                    UPDATE site_admins SET removed_at = GREATEST(UTC_TIMESTAMP(6), appointed_at)
                    WHERE login = ? AND active
                    """, person.login());
            if (changed == 0) {
                throw new StoreException(person.name() + " is not an administrator.");
            }
            update(connection, "UPDATE admin_accounts SET password = NULL, code_hash = NULL WHERE login = ?",
                    person.login());
            update(connection, "DELETE FROM admin_sessions WHERE login = ?", person.login());
            log(connection, LogEvent.Action.REMOVE_ADMIN, person);
            return null;
        });
    }

    private static int update(Connection connection, String sql, String argument) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, argument);
            return update.executeUpdate();
        }
    }

    private static void log(Connection connection, LogEvent.Action action, Person person) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO log_outbox (event_id, journal, happened_at, actor, action, details)
                VALUES (?, 'SUPERADMIN_ACTIONS', UTC_TIMESTAMP(6), ?, ?, JSON_OBJECT('user', ?, 'name', ?))
                """)) {
            insert.setString(1, UUID.randomUUID().toString());
            insert.setString(2, ACCOUNT);
            insert.setString(3, action.name());
            insert.setString(4, person.login());
            insert.setString(5, person.name());
            insert.executeUpdate();
        }
    }

    /**
     * How many events the admin server has not taken to MongoDB yet.
     * @param journal the part of the log
     * @return the number, normally 0
     */
    public int waitingEvents(LogEvent.Journal journal) {
        return run(connection -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT COUNT(*) FROM log_outbox WHERE journal = ?")) {
                query.setString(1, journal.name());
                try (ResultSet row = query.executeQuery()) {
                    row.next();
                    return row.getInt(1);
                }
            }
        });
    }

    private static Person person(ResultSet row) throws SQLException {
        String lastName = row.getString("last_name");
        return new Person(row.getString("login"),
                lastName == null ? row.getString("first_name") : row.getString("first_name") + " " + lastName);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        LocalDateTime time = row.getObject(column, LocalDateTime.class);
        return time == null ? null : time.toInstant(ZoneOffset.UTC);
    }
}
