package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PluginMessageSecurityTest {

    private static final String SECRET = "test-secret-for-sourcevolt-32-bytes-minimum";

    @Test
    void authenticatesAndReturnsOriginalPayload() {
        byte[] payload = new byte[] {1, 2, 3, 4, 5};
        byte[] envelope = PluginMessageSecurity.sign(payload, SECRET);
        assertArrayEquals(payload, PluginMessageSecurity.verify(envelope, SECRET));
    }

    @Test
    void rejectsTamperedPayload() {
        byte[] envelope = PluginMessageSecurity.sign(new byte[] {10, 20, 30}, SECRET);
        envelope[envelope.length - 33] ^= 0x01;
        assertNull(PluginMessageSecurity.verify(envelope, SECRET));
    }

    @Test
    void rejectsWrongSecret() {
        byte[] envelope = PluginMessageSecurity.sign(new byte[] {7}, SECRET);
        assertNull(PluginMessageSecurity.verify(envelope, "different-secret-with-at-least-32-bytes"));
    }

    @Test
    void rejectsReplayOfAnAlreadyVerifiedEnvelope() {
        byte[] envelope = PluginMessageSecurity.sign(new byte[] {9, 8, 7}, SECRET);
        assertArrayEquals(new byte[] {9, 8, 7}, PluginMessageSecurity.verify(envelope, SECRET));
        assertNull(PluginMessageSecurity.verify(envelope, SECRET));
    }

    @Test
    void refusesWeakSecrets() {
        assertThrows(IllegalArgumentException.class,
                () -> PluginMessageSecurity.sign(new byte[] {1}, "too-short"));
        assertNull(PluginMessageSecurity.verify(new byte[] {1}, ""));
    }

    @Test
    void rejectsOversizedPayloads() {
        assertThrows(IllegalArgumentException.class,
                () -> PluginMessageSecurity.sign(new byte[1_048_577], SECRET));
    }
}
