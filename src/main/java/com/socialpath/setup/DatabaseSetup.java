package com.socialpath.setup;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.Map;

/**
 * Prepares the databases before the site starts, as a program of its own
 * (the "setup" service in docker-compose.yml): updates the schema and gives
 * the site, the administrators' server and the superadmin's program an
 * account each. Only this program
 * knows the passwords of the databases' owners, so whoever breaks into the
 * site still cannot appoint an administrator. Running it again changes only
 * what has to be changed.
 */
public final class DatabaseSetup {

    private DatabaseSetup() {
    }

    public static void main(String[] args) {
        Map<String, String> env = System.getenv();
        String database = env.getOrDefault("DB_NAME", "socialpath");
        // Checked first, so a wrong password changes nothing.
        String superadminPassword = SuperadminPassword.of(env.get("SUPERADMIN_PASSWORD"));

        DriverManagerDataSource owner = new DriverManagerDataSource("jdbc:mysql://" + env.get("DB_HOST") + ":"
                + env.getOrDefault("DB_PORT", "3306") + "/" + database + "?createDatabaseIfNotExist=true",
                env.get("DB_OWNER"), env.get("DB_OWNER_PASSWORD"));
        Flyway.configure().dataSource(owner).load().migrate();
        MySqlAccounts mySql = new MySqlAccounts(new JdbcTemplate(owner), database);
        mySql.site(env.get("DB_PASSWORD"));
        mySql.admin(env.get("DB_ADMIN_PASSWORD"));
        mySql.superadmin(superadminPassword);

        try (MongoClient client = MongoClients.create(env.get("MONGO_OWNER_URI"))) {
            MongoAccounts mongo = new MongoAccounts(client, env.getOrDefault("MONGO_DATABASE", "socialpath_log"));
            mongo.admin(env.get("MONGO_PASSWORD"));
            mongo.superadmin(superadminPassword);
        }
        System.out.println(superadminPassword == null
                ? "The databases are ready. SUPERADMIN_PASSWORD is not set: the superadmin's program cannot sign in."
                : "The databases are ready.");
    }
}
