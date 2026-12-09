package com.sourcevolt.anticheatvolt.universal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VersionCompatibilityTest {

    @Test
    void paperMinimumIsExactlyOneTwentyOneEleven() {
        assertFalse(Version.V1_21_10.isNewerOrEquals(Version.V1_21_11));
        assertTrue(Version.V1_21_11.isNewerOrEquals(Version.V1_21_11));
        assertFalse(Version.HIGHER.isKnownVersion());
        assertFalse(Version.LOWER.isKnownVersion());
        assertTrue(Version.V1_21_11.isKnownVersion());
    }
}
