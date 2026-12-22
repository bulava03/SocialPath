package com.socialpath.desktop.settings;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AppConfigTest {

    @Test
    void server_IsBuiltIn_UnlessTheEnvironmentNamesAnother() {
        Properties builtIn = new Properties();
        builtIn.setProperty("server", "https://social.example.com");

        assertEquals("https://social.example.com", AppConfig.server(Map.of(), builtIn).toString());
        assertEquals("https://social.example.com",
                AppConfig.server(Map.of(AppConfig.SERVER_VARIABLE, " "), builtIn).toString());
        assertEquals("http://localhost:8081",
                AppConfig.server(Map.of(AppConfig.SERVER_VARIABLE, "http://localhost:8081"), builtIn).toString());
    }

    @Test
    void builtInAddress_IsFilledInByTheBuild() {
        assertNotNull(AppConfig.server());
    }
}
