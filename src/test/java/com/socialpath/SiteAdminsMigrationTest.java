package com.socialpath;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** V16: when an administrator counts as active. */
class SiteAdminsMigrationTest extends MigrationTest {

    private int activeAfter(String dates) {
        jdbc.update("DELETE FROM site_admins");
        jdbc.update("INSERT INTO site_admins (login, appointed_at, removed_at) VALUES ('anna', " + dates + ")");
        return jdbc.queryForObject("SELECT COUNT(*) FROM site_admins WHERE active", Integer.class);
    }

    @Test
    void anAdministrator_IsActive_UntilRemoved_AndOnceAppointedAgain() {
        migrateTo("16");
        jdbc.update("INSERT INTO users (login, password, first_name, email, phone) "
                + "VALUES ('anna', 'hash', 'Anna', 'anna@example.com', '+12015550123')");

        assertEquals(1, activeAfter("'2026-03-01', NULL"));
        assertEquals(0, activeAfter("'2026-03-01', '2026-04-10'"));
        assertEquals(1, activeAfter("'2026-05-05', '2026-04-10'"));
        // Removed at the very same moment: the safe answer.
        assertEquals(0, activeAfter("'2026-05-05', '2026-05-05'"));

        jdbc.update("DELETE FROM users");
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM site_admins", Integer.class));
    }
}
