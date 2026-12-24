package com.socialpath.setup;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** The accounts in MySQL and what each of them may do. */
public class MySqlAccounts {

    /** The site's account. */
    public static final String SITE = "socialpath_site";
    /** The account of the superadmin's program. */
    public static final String SUPERADMIN = "superadmin";

    /** The account of the administrators' server. */
    public static final String ADMIN = "socialpath_admin";

    private static final String ADMINS_TABLE = "site_admins";
    /** What the site has no business with. */
    private static final Set<String> CLOSED_TO_SITE = Set.of(ADMINS_TABLE, "admin_accounts", "admin_sessions",
            "review_tasks", "log_outbox", "deleted_publications", "deleted_publication_media",
            "deleted_publication_reactions", "deleted_publication_reaction_totals");

    /** What the site passes to the administrators and gets from them, without learning who they are. */
    private static final Map<String, String> SITE_RIGHTS = Map.of(
            "reports", "SELECT (id, kind, publication_id, user_login, reporter_login, reason, comment, created_at, outcome, "
                    + "closed_at), INSERT (kind, publication_id, post_ref, parent_ref, user_login, reporter_login, reason, "
                    + "comment, created_at)",
            "decisions", "SELECT (id, kind, user_login, reason, note, closed_with, post_text, made_at, blocked_until, lifted_at, overturned_by, "
                    + "restorable_until, moot_at, moot_reason)",
            "appeals", "SELECT (id, decision_id, instance, text, created_at, status, conclusion, closed_at), "
                    + "INSERT (decision_id, instance, text, created_at)",
            "notifications", "SELECT, UPDATE (read_at)");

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
     * Lets the site work with its data. Of the administrators it knows
     * nothing: not who they are, nor how they sign in, nor what they do. It
     * cannot change the schema either.
     * @param password the password
     */
    public void site(String password) {
        account(SITE, password, "");
        List<String> tables = jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = ? AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'
                """, String.class, database);
        for (String table : tables) {
            if (CLOSED_TO_SITE.contains(table)) {
                // Given by earlier versions of this setup.
                jdbc.execute("REVOKE IF EXISTS ALL PRIVILEGES ON TABLE `" + database + "`.`" + table + "` FROM '" + SITE
                        + "'@'%'");
            } else {
                grant(SITE_RIGHTS.getOrDefault(table, "SELECT, INSERT, UPDATE, DELETE"), table, SITE);
            }
        }
        // Procedures work with their author's rights: these reach deleted posts, which the site does not.
        grant("EXECUTE", "PROCEDURE", "delete_thread", SITE);
        grant("EXECUTE", "PROCEDURE", "forget_reactions", SITE);
    }

    /**
     * Lets the administrators' server sign administrators in, look at posts
     * and reports, delete posts, block users and carry the log to MongoDB. It
     * cannot appoint anybody, change what users write, or see their passwords
     * and contacts.
     * @param password the password
     */
    public void admin(String password) {
        account(ADMIN, password, "");
        grant("SELECT", ADMINS_TABLE, ADMIN);
        grant("SELECT (login, first_name, last_name, image_id, pending_since, ban), UPDATE (ban)", "users", ADMIN);
        for (String table : List.of("publications", "publication_media", "video_jobs")) {
            grant("SELECT", table, ADMIN);
        }
        grant("SELECT (id, name)", "social_groups", ADMIN);
        grant("SELECT, UPDATE (task_id, outcome, closed_at)", "reports", ADMIN);
        grant("SELECT, INSERT, UPDATE", "review_tasks", ADMIN);
        grant("SELECT, INSERT", "notifications", ADMIN);
        // Posts are deleted, put back and deleted for good only through the procedures.
        grant("SELECT", "deleted_publications", ADMIN);
        grant("SELECT", "deleted_publication_media", ADMIN);
        grant("SELECT, INSERT, UPDATE (lifted_at, overturned_by, moot_at, moot_reason, closed_with)", "decisions", ADMIN);
        // An appeal is answered, but its words stay the user's.
        grant("SELECT, UPDATE (status, assignee_login, assigned_at, conclusion, closed_at)", "appeals", ADMIN);
        for (String procedure : List.of("archive_thread", "archive_author", "restore_thread", "purge_thread", "forget_post")) {
            grant("EXECUTE", "PROCEDURE", procedure, ADMIN);
        }
        grant("SELECT, UPDATE (password, code_hash, code_expires_at, failed_attempts, locked_until)", "admin_accounts",
                ADMIN);
        grant("SELECT, INSERT, UPDATE, DELETE", "admin_sessions", ADMIN);
        grant("SELECT, INSERT, DELETE", "log_outbox", ADMIN);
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
        // Gives out one-time codes and takes passwords away, without seeing any.
        grant("SELECT (login, has_password), INSERT (login), "
                + "UPDATE (password, code_hash, code_expires_at, failed_attempts, locked_until)", "admin_accounts", SUPERADMIN);
        grant("SELECT (login), DELETE", "admin_sessions", SUPERADMIN);
        // How many decisions an administrator has made, and how many were mistaken.
        grant("SELECT (id, admin_login, overturned_by)", "decisions", SUPERADMIN);
        grant("SELECT (decision_id)", "appeals", SUPERADMIN);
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
