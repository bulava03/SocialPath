package com.socialpath.superadmin.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalAddressTest {

    @Test
    void thisComputer_IsAccepted() {
        assertEquals(new LocalAddress("127.0.0.1", 3307), LocalAddress.parse("127.0.0.1:3307"));
        assertEquals("localhost:3307", LocalAddress.parse("localhost:3307").toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"db.example.com:3306", "192.168.0.5:3306", "127.0.0.1.example.com:3306", "127.0.0.1", ":3306",
        "127.0.0.1:port", "user@127.0.0.1:3306"})
    void anythingElse_IsRefused(String address) {
        assertThrows(IllegalArgumentException.class, () -> LocalAddress.parse(address));
    }
}
