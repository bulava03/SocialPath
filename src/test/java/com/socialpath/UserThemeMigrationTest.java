package com.socialpath;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** V15 gives everyone who already has an account the look the site had. */
class UserThemeMigrationTest extends MigrationTest {

    private void user(String login) {
        jdbc.update("INSERT INTO users (login, password, first_name, email, phone) VALUES (?, 'hash', 'Anna', ?, '+12015550123')",
                login, login + "@example.com");
    }

    @Test
    void existingUsers_GetClassic() {
        migrateTo("14");
        user("anna");
        user("bob");

        migrateTo("15");

        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM user_themes WHERE theme = 'CLASSIC'", Integer.class));
        Map<String, Object> anna = jdbc.queryForMap("SELECT * FROM user_themes WHERE user_login = 'anna'");
        assertEquals("PICTURE", anna.get("background"));
        assertEquals("#4fb3a5", anna.get("accent"));
    }

    @Test
    void theme_IsOneOfTheKnown_AndGoesWithItsUser() {
        migrateTo("14");
        user("anna");
        migrateTo("15");

        assertThrows(DataAccessException.class, () -> jdbc.update("UPDATE user_themes SET theme = 'NEON'"));

        jdbc.update("DELETE FROM users WHERE login = 'anna'");
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM user_themes", Integer.class));
    }
}
