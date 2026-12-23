package com.socialpath.setup;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

/** The accounts in MySQL and what each of them may do. */
public class MySqlAccounts {

    /** The site's account. */
    public static final String SITE = "socialpath_site";
    /** The account of the superadmin's program. */
    public static final String SUPERADMIN = "superadmin";

    private static final String ADMINS_TABLE = "site_admins";

    private final JdbcTemplate jdbc;
    private final String database;

    /**
     * Creates the helper.
     * @param jdbc a connection as the owner of the database
     * @param database the site's database, with the schema up to date
     */
    public MySqlAccounts(JdbcTemplate jdbc, String database) {
        this.jdbc = jdbc;
        this.database = database;
    }

    /**
     * Lets the site work with its data, and only read who the administrators
     * are. It cannot change the schema either.
     * @param password the password
     */
    public void site(String password) {
        account(SITE, password, "");
        List<String> tables = jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = ? AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'
                """, String.class, database);
        for (String table : tables) {
            grant(table.equals(ADMINS_TABLE) ? "SELECT" : "SELECT, INSERT, UPDATE, DELETE", table, SITE);
        }
        // For deleting threads; the procedure works with its author's rights.
        grant("EXECUTE", "PROCEDURE", "delete_thread", SITE);
    }

    /**
     * Lets the superadmin's program appoint and remove administrators and
     * write that down. Of the users it sees only what tells who is who: no
     * password hashes, phone numbers or addresses.
     * @param password the password, or null to close the account
     */
    public void superadmin(String password) {
        if (password == null) {
            jdbc.execute("DROP USER IF EXISTS '" + SUPERADMIN + "'@'%'");
            return;
        }
        // Guessing is stopped by the database itself, whatever program does it.
        account(SUPERADMIN, password, " FAILED_LOGIN_ATTEMPTS 5 PASSWORD_LOCK_TIME 1 ACCOUNT UNLOCK");
        grant("SELECT, INSERT, UPDATE (removed_at, appointed_at)", ADMINS_TABLE, SUPERADMIN);
        grant("SELECT (login, first_name, last_name, pending_since)", "users", SUPERADMIN);
        grant("SELECT, INSERT", "log_outbox", SUPERADMIN);
    }

    private void account(String name, String password, String options) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("No password for the account " + name);
        }
        jdbc.update("CREATE USER IF NOT EXISTS '" + name + "'@'%' IDENTIFIED BY ?", password);
        // For an existing one this sets the password anew, so changing it takes only a restart.
        jdbc.update("ALTER USER '" + name + "'@'%' IDENTIFIED BY ?" + options, password);
    }

    private void grant(String rights, String table, String account) {
        grant(rights, "TABLE", table, account);
    }

    private void grant(String rights, String kind, String name, String account) {
        jdbc.execute("GRANT " + rights + " ON " + kind + " `" + database + "`.`" + name + "` TO '" + account + "'@'%'");
    }
}
