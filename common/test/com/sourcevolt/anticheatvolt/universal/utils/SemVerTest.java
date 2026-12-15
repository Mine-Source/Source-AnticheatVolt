package com.sourcevolt.anticheatvolt.universal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SemVerTest {

    @Test
    void parsesNumericComponentsWithoutLexicographicComparison() {
        SemVer version = SemVer.parse("1.21.11");

        assertEquals(1, version.getMajor());
        assertEquals(21, version.getMinor());
        assertEquals(11, version.getPatch());
        assertEquals("1.21.11", version.toFormattedString());
        assertTrue(SemVer.parse("1.10.0").isNewerThan(SemVer.parse("1.9.99")));
    }

    @Test
    void releaseIsNewerThanPrerelease() {
        SemVer alpha = SemVer.parse("2.0.0-alpha");
        SemVer beta = SemVer.parse("2.0.0-beta");
        SemVer release = SemVer.parse("2.0.0");

        assertTrue(beta.isNewerThan(alpha));
        assertTrue(release.isNewerThan(beta));
        assertFalse(alpha.isNewerThan(release));
    }

    @Test
    void parsesSuffixCaseInsensitively() {
        assertEquals(SemVer.Suffix.ALPHA, SemVer.parse("1.2.3-alpha").getSuffix());
        assertEquals(SemVer.Suffix.BETA, SemVer.parse("1.2.3-BETA").getSuffix());
    }

    @Test
    void rejectsMissingOrNonNumericMajorVersion() {
        assertNull(SemVer.parse(""));
        assertNull(SemVer.parse("not-a-version"));
    }

    @Test
    void formatsZeroPatchWithoutTrailingZero() {
        assertEquals("1.21", SemVer.parse("1.21.0").toFormattedString());
        assertEquals("1.21-ALPHA", SemVer.parse("1.21.0-alpha").toFormattedString());
    }
}
