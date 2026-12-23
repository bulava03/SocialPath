package com.socialpath;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * V23: deleting a thread keeps nobody from writing in the others. Only those
 * right beside it wait for a moment: MySQL locks the gap between them itself.
 */
class DeleteThreadLocksTest extends MigrationTest {

    private void post(int id, String parent) {
        jdbc.update("INSERT INTO publications (id, author_login, parent_id, root_id, text, created_at) VALUES ("
                + id + ", 'anna', " + parent + ", " + parent + ", 'Text', NOW(6))");
    }

    @Test
    void whileOneThreadIsDeleted_OthersGetReplies() throws SQLException {
        migrateTo("latest");
        jdbc.update("INSERT INTO users (login, password, first_name, email, phone) "
                + "VALUES ('anna', 'hash', 'Anna', 'anna@example.com', '+12015550123')");
        for (int id = 10; id <= 90; id += 10) {
            post(id, "NULL");
            post(id + 1, String.valueOf(id));
        }
        String url = MySqlRepositoryTest.MYSQL.getJdbcUrl().replaceFirst("/" + MySqlRepositoryTest.MYSQL.getDatabaseName(),
                "/" + jdbc.queryForObject("SELECT DATABASE()", String.class));

        try (Connection deleting = new DriverManagerDataSource(url, "root", MySqlRepositoryTest.MYSQL.getPassword())
                .getConnection(); Statement delete = deleting.createStatement()) {
            deleting.setAutoCommit(false);
            delete.execute("CALL delete_thread(50)");

            // The deletion is not committed yet; a lock would end this with an error in a second.
            jdbc.execute("SET SESSION innodb_lock_wait_timeout = 1");
            post(101, "10");
            post(102, "90");
            post(103, "NULL");
            deleting.commit();
        }
        assertEquals(19, jdbc.queryForObject("SELECT COUNT(*) FROM publications", Integer.class));
    }
}
