package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.ByteBuffer;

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
    void rejectsTamperedHeader() {
        byte[] envelope = PluginMessageSecurity.sign(new byte[] {4, 5, 6}, SECRET);
        envelope[0] ^= 0x01;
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

    @Test
    void rejectsTruncatedAndExtendedEnvelopes() {
        byte[] envelope = PluginMessageSecurity.sign(new byte[] {1, 2}, SECRET);
        byte[] truncated = java.util.Arrays.copyOf(envelope, envelope.length - 1);
        byte[] extended = java.util.Arrays.copyOf(envelope, envelope.length + 1);
        assertNull(PluginMessageSecurity.verify(truncated, SECRET));
        assertNull(PluginMessageSecurity.verify(extended, SECRET));
        assertNull(PluginMessageSecurity.verify(null, SECRET));
    }

    @Test
    void rejectsImpossibleDeclaredPayloadLength() {
        byte[] envelope = PluginMessageSecurity.sign(new byte[] {1, 2}, SECRET);
        ByteBuffer.wrap(envelope).putInt(4 + Long.BYTES + 16, Integer.MAX_VALUE);
        assertNull(PluginMessageSecurity.verify(envelope, SECRET));
    }

    @Test
    void rejectsExpiredAndFutureDatedEnvelopes() {
        byte[] expired = PluginMessageSecurity.sign(new byte[] {1}, SECRET);
        ByteBuffer.wrap(expired).putLong(4, System.currentTimeMillis() - 30_001L);
        assertNull(PluginMessageSecurity.verify(expired, SECRET));

        byte[] future = PluginMessageSecurity.sign(new byte[] {2}, SECRET);
        ByteBuffer.wrap(future).putLong(4, System.currentTimeMillis() + 30_001L);
        assertNull(PluginMessageSecurity.verify(future, SECRET));
    }
}
