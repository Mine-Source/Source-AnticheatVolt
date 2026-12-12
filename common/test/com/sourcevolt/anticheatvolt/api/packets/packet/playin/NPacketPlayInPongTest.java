package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

class NPacketPlayInPongTest {

    @Test
    void readsModernPongIdAsFullInteger() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {0x12, 0x34, 0x56, 0x78});
        try {
            NPacketPlayInPong packet = new NPacketPlayInPong();
            packet.read(serializer, Version.V1_17);
            assertEquals(0x12345678L, packet.id);
            assertEquals(0, serializer.readableBytes());
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsLegacyUnsignedTransactionId() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) 0xFE});
        try {
            NPacketPlayInPong packet = new NPacketPlayInPong();
            packet.read(serializer, Version.V1_9);
            assertEquals(254L, packet.id);
            assertEquals(0, serializer.readableBytes());
        } finally {
            serializer.release();
        }
    }

    @Test
    void preservesSignedTransactionIdOnOldestProtocol() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) 0xFE});
        try {
            NPacketPlayInPong packet = new NPacketPlayInPong();
            packet.read(serializer, Version.V1_8);
            assertEquals(-2L, packet.id);
            assertEquals(0, serializer.readableBytes());
        } finally {
            serializer.release();
        }
    }
}
