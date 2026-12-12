package com.sourcevolt.anticheatvolt.universal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VersionCompatibilityTest {

    @Test
    void versionNameResolutionPrefersTheLongestSupportedTokenAndRequiresABoundary() {
        assertEquals(Version.V1_21_11, Version.getVersionByName("1.21.11-R0.1-SNAPSHOT"));
        assertEquals(Version.V1_20_6, Version.getVersionByName("1.20.6"));
        assertEquals(Version.V1_21_8, Version.getVersionByName("1.21.8"));
        assertEquals(Version.HIGHER, Version.getVersionByName("1.21.110"));
        assertEquals(Version.HIGHER, Version.getVersionByName(null));
    }

    @Test
    void paperMinimumIsExactlyOneTwentyOneEleven() {
        assertFalse(Version.V1_21_10.isNewerOrEquals(Version.V1_21_11));
        assertTrue(Version.V1_21_11.isNewerOrEquals(Version.V1_21_11));
        assertFalse(Version.HIGHER.isKnownVersion());
        assertFalse(Version.LOWER.isKnownVersion());
        assertTrue(Version.V1_21_11.isKnownVersion());
    }
}
