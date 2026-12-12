package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

class NPacketPlayOutEntityVelocityTest {

    @Test
    void readsMinecraft12111CompactVelocityVector() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {
                0x23, // entity ID 35
                (byte) 0xF1, (byte) 0xFF, (byte) 0xFF, (byte) 0xFC, (byte) 0xBF, (byte) 0xFE
        });
        try {
            NPacketPlayOutEntityVelocity packet = new NPacketPlayOutEntityVelocity();
            packet.read(serializer, Version.V1_21_11);
            assertEquals(35, packet.entityId);
            assertEquals(0.5D, packet.vec.getX(), 0.0001D);
            assertEquals(-0.25D, packet.vec.getY(), 0.0001D);
            assertEquals(1.0D, packet.vec.getZ(), 0.0001D);
        } finally {
            serializer.release();
        }
    }

    @Test
    void keepsLegacyShortVectorFor12110() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {
                0x23, 0x00, 0x10, (byte) 0xFF, (byte) 0xF0, 0x00, 0x20
        });
        try {
            NPacketPlayOutEntityVelocity packet = new NPacketPlayOutEntityVelocity();
            packet.read(serializer, Version.V1_21_10);
            assertEquals(35, packet.entityId);
            assertEquals(16.0D, packet.vec.getX(), 0.0D);
            assertEquals(-16.0D, packet.vec.getY(), 0.0D);
            assertEquals(32.0D, packet.vec.getZ(), 0.0D);
        } finally {
            serializer.release();
        }
    }
}
