package com.socialpath.desktop.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerAddressTest {

    @ParameterizedTest
    @CsvSource({
        "https://social.example.com, https://social.example.com",
        "social.example.com, https://social.example.com",
        " HTTPS://Social.Example.com:8443/user/page?x=1 , https://social.example.com:8443",
        "localhost:8080, http://localhost:8080",
        "http://127.0.0.1:8081/, http://127.0.0.1:8081",
        "http://[::1]:8080, http://[::1]:8080"
    })
    void parse_KeepsOnlySchemeHostAndPort(String typed, String expected) {
        assertEquals(expected, ServerAddress.parse(typed).toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "https://", "not an address", "ftp://example.com", "https://user@example.com"})
    void parse_Unusable_IsRefused(String typed) {
        assertThrows(IllegalArgumentException.class, () -> ServerAddress.parse(typed));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://social.example.com", "http://192.168.0.5:8080", "http://localhost.example.com"})
    void parse_PlainHttpToAnotherComputer_IsRefused(String typed) {
        // The password would cross the network readable.
        Exception error = assertThrows(IllegalArgumentException.class, () -> ServerAddress.parse(typed));

        assertTrue(error.getMessage().contains("https://"));
    }

    @Test
    void parse_Null_IsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ServerAddress.parse(null));
    }
}
