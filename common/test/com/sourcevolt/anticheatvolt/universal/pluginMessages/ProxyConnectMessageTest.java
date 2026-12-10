package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import org.junit.jupiter.api.Test;

class ProxyConnectMessageTest {

    @Test
    void roundTripsThroughTheSharedMessageCodec() throws IOException {
        ProxyConnectMessage original = new ProxyConnectMessage("survival-01");

        NegativityMessage decoded = NegativityMessagesManager.readMessage(
                NegativityMessagesManager.writeMessage(original));

        assertInstanceOf(ProxyConnectMessage.class, decoded);
        assertEquals("survival-01", ((ProxyConnectMessage) decoded).getServerName());
    }

    @Test
    void rejectsTrailingBytesAfterAValidMessage() throws IOException {
        byte[] encoded = NegativityMessagesManager.writeMessage(new ProxyConnectMessage("survival-01"));
        byte[] withTrailingByte = java.util.Arrays.copyOf(encoded, encoded.length + 1);
        withTrailingByte[withTrailingByte.length - 1] = 0x5A;

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(withTrailingByte));
    }

    @Test
    void rejectsEmptyPayloads() {
        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(new byte[0]));
    }

    @Test
    void rejectsMalformedOptionalAlertHoverInsteadOfTreatingItAsAbsent() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeByte(AlertMessage.MESSAGE_ID);
            output.writeUTF("00000000-0000-0000-0000-000000000001");
            output.writeUTF("Reach");
            output.writeInt(90);
            output.writeInt(40);
            // Invalid modified UTF-8 sequence in the optional hover key.
            output.writeShort(1);
            output.writeByte(0xC0);
            output.writeLong(1L);
        }

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(bytes.toByteArray()));
    }

    @Test
    void rejectsNegativeCollectionCounts() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeByte(ClientModsListMessage.MESSAGE_ID);
            output.writeInt(-1);
        }

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(bytes.toByteArray()));
    }

    @Test
    void rejectsOversizedProxyPluginCountsBeforeReadingEntries() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeByte(ProxyPingMessage.MESSAGE_ID);
            output.writeInt(1);
            output.writeInt(4097);
        }

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(bytes.toByteArray()));
    }

    @Test
    void normalizesUnknownSanctionEnumValuesToIOException() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeByte(ProxyExecuteBanMessage.MESSAGE_ID);
            output.writeLong(0L);
            output.writeLong(1L);
            output.writeUTF("test");
            output.writeUTF("admin");
            output.writeUTF("NOT_A_SANCTION_TYPE");
        }

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(bytes.toByteArray()));
    }

    @Test
    void rejectsUnknownNestedRedisMessageIds() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeByte(RedisNegativityMessage.MESSAGE_ID);
            output.writeUTF("00000000-0000-0000-0000-000000000001");
            output.writeUTF("proxy-a");
            output.writeByte(127);
        }

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(bytes.toByteArray()));
    }

    @Test
    void rejectsRecursiveRedisMessageNesting() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeByte(RedisNegativityMessage.MESSAGE_ID);
            output.writeUTF("00000000-0000-0000-0000-000000000001");
            output.writeUTF("proxy-a");
            output.writeByte(RedisNegativityMessage.MESSAGE_ID);
        }

        assertThrows(IOException.class, () -> NegativityMessagesManager.readMessage(bytes.toByteArray()));
    }

    @Test
    void rejectsInvalidServerNames() {
        assertThrows(IllegalArgumentException.class, () -> new ProxyConnectMessage(""));
        assertThrows(IllegalArgumentException.class, () -> new ProxyConnectMessage("x".repeat(129)));
    }
}
