package com.socialpath.setup;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

import java.util.List;

/** The accounts in MongoDB. Nobody may change or delete what has been logged. */
public class MongoAccounts {

    private final MongoDatabase database;
    private final String name;

    /**
     * Creates the helper.
     * @param client a connection as the owner of MongoDB
     * @param name the database with the log
     */
    public MongoAccounts(MongoClient client, String name) {
        this.database = client.getDatabase(name);
        this.name = name;
    }

    /**
     * Lets the administrators' server add to the log and read it.
     * @param password the password
     */
    public void admin(String password) {
        // The site carried the log in an earlier version.
        drop(MySqlAccounts.SITE);
        role("log_writer", List.of("find", "insert", "createCollection", "createIndex"));
        account(MySqlAccounts.ADMIN, password, "log_writer");
    }

    /**
     * Lets the superadmin's program read the log.
     * @param password the password, or null to close the account
     */
    public void superadmin(String password) {
        if (password == null) {
            drop(MySqlAccounts.SUPERADMIN);
            return;
        }
        role("log_reader", List.of("find"));
        account(MySqlAccounts.SUPERADMIN, password, "log_reader");
    }

    private void drop(String login) {
        if (exists("usersInfo", login, "users")) {
            database.runCommand(new Document("dropUser", login));
        }
    }

    private boolean exists(String command, String what, String field) {
        return !database.runCommand(new Document(command, what)).getList(field, Document.class).isEmpty();
    }

    private void role(String role, List<String> actions) {
        // An empty collection name stands for every collection of the database.
        Document privilege = new Document("resource", new Document("db", name).append("collection", ""))
                .append("actions", actions);
        database.runCommand(new Document(exists("rolesInfo", role, "roles") ? "updateRole" : "createRole", role)
                .append("privileges", List.of(privilege)).append("roles", List.of()));
    }

    private void account(String login, String password, String role) {
        database.runCommand(new Document(exists("usersInfo", login, "users") ? "updateUser" : "createUser", login)
                .append("pwd", password).append("roles", List.of(role)));
    }
}
