package com.socialpath.superadmin.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OneTimeCodeTest {

    @Test
    void codes_AreEasyToRead_AndDiffer() {
        OneTimeCode code = OneTimeCode.random();
        assertTrue(code.text().matches("([A-HJ-NP-Z2-9]{4}-){3}[A-HJ-NP-Z2-9]{4}"), code.text());
        assertNotEquals(code, OneTimeCode.random());
    }

    /** The admin server's tests appoint with SHA2('ABCDEFGHJKLMNPQR', 256) in the database. */
    @Test
    void theHash_IsOfTheCodeWithoutDashes() {
        assertEquals(new OneTimeCode("ABCDEFGHJKLMNPQR").hash(), new OneTimeCode("ABCD-EFGH-JKLM-NPQR").hash());
        assertEquals(64, OneTimeCode.random().hash().length());
    }
}
