package com.sourcevolt.anticheatvolt.api.packets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutExplosion;
import com.sourcevolt.anticheatvolt.universal.Version;

class ExplosionPacketTest {

    @Test
    void retainsAffectedBlockCoordinatesFromLegacyExplosionFormat() {
        ByteBuffer bytes = ByteBuffer.allocate(64);
        bytes.putDouble(10.0D).putDouble(20.0D).putDouble(-5.0D);
        bytes.putFloat(4.0F);
        putVarInt(bytes, 2);
        bytes.put((byte) 1).put((byte) -2).put((byte) 3);
        bytes.put((byte) -1).put((byte) 0).put((byte) 2);
        bytes.putFloat(0.1F).putFloat(0.2F).putFloat(0.3F);

        NPacketPlayOutExplosion packet = new NPacketPlayOutExplosion();
        packet.read(new PacketSerializer(null, usedBytes(bytes)), Version.V1_21_6);

        assertEquals(2, packet.affectedBlocks.size());
        assertEquals(11, packet.affectedBlocks.get(0).getX());
        assertEquals(18, packet.affectedBlocks.get(0).getY());
        assertEquals(-2, packet.affectedBlocks.get(0).getZ());
        assertEquals(9, packet.affectedBlocks.get(1).getX());
        assertEquals(20, packet.affectedBlocks.get(1).getY());
        assertEquals(-3, packet.affectedBlocks.get(1).getZ());
    }

    @Test
    void rejectsUnboundedAffectedBlockCounts() {
        ByteBuffer bytes = ByteBuffer.allocate(32);
        bytes.putDouble(0.0D).putDouble(0.0D).putDouble(0.0D);
        bytes.putFloat(4.0F);
        putVarInt(bytes, 4097);

        NPacketPlayOutExplosion packet = new NPacketPlayOutExplosion();
        assertThrows(IllegalArgumentException.class,
                () -> packet.read(new PacketSerializer(null, usedBytes(bytes)), Version.V1_21_6));
    }

    @Test
    void modernExplosionFormatDoesNotInventAnAffectedBlockList() {
        ByteBuffer bytes = ByteBuffer.allocate(48);
        bytes.putDouble(1.0D).putDouble(2.0D).putDouble(3.0D);
        bytes.putDouble(0.1D).putDouble(0.2D).putDouble(0.3D);

        NPacketPlayOutExplosion packet = new NPacketPlayOutExplosion();
        packet.read(new PacketSerializer(null, usedBytes(bytes)), Version.V1_21_8);

        assertTrue(packet.affectedBlocks.isEmpty());
        assertEquals(0.1D, packet.vec.getX(), 1.0E-9D);
        assertEquals(0.2D, packet.vec.getY(), 1.0E-9D);
        assertEquals(0.3D, packet.vec.getZ(), 1.0E-9D);
    }

    private static byte[] usedBytes(ByteBuffer buffer) {
        byte[] bytes = new byte[buffer.position()];
        buffer.flip();
        buffer.get(bytes);
        return bytes;
    }

    private static void putVarInt(ByteBuffer buffer, int value) {
        while ((value & 0xFFFFFF80) != 0) {
            buffer.put((byte) ((value & 0x7F) | 0x80));
            value >>>= 7;
        }
        buffer.put((byte) value);
    }
}
