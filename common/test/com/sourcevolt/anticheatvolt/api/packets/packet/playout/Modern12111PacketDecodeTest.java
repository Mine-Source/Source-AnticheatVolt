package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

class Modern12111PacketDecodeTest {

    @Test
    void readsEntityPositionSyncPacket() {
        ByteBuffer bytes = ByteBuffer.allocate(1 + 48 + 8 + 1).order(ByteOrder.BIG_ENDIAN);
        bytes.put((byte) 35);
        bytes.putDouble(10.25).putDouble(70.0).putDouble(-4.5);
        bytes.putDouble(0.1).putDouble(-0.2).putDouble(0.3);
        bytes.putFloat(90.0F).putFloat(-15.0F).put((byte) 1);
        PacketSerializer serializer = new PacketSerializer(null, bytes.array());
        try {
            NPacketPlayOutEntityPositionSync packet = new NPacketPlayOutEntityPositionSync();
            packet.read(serializer, Version.V1_21_11);
            assertEquals(35, packet.entityId);
            assertEquals(10.25D, packet.x);
            assertEquals(70.0D, packet.y);
            assertEquals(-4.5D, packet.z);
            assertEquals(0.1D, packet.deltaX);
            assertEquals(-0.2D, packet.deltaY);
            assertEquals(0.3D, packet.deltaZ);
            assertEquals(90.0F, packet.yaw);
            assertEquals(-15.0F, packet.pitch);
            assertTrue(packet.onGround);
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsModernEntityTeleportWithRelativeFlags() {
        ByteBuffer bytes = ByteBuffer.allocate(1 + 48 + 8 + 4 + 1).order(ByteOrder.BIG_ENDIAN);
        bytes.put((byte) 35);
        bytes.putDouble(1.0).putDouble(2.0).putDouble(3.0);
        bytes.putDouble(0.0).putDouble(0.0).putDouble(0.0);
        bytes.putFloat(45.0F).putFloat(10.0F);
        bytes.putInt(0x00000100).put((byte) 1);
        PacketSerializer serializer = new PacketSerializer(null, bytes.array());
        try {
            NPacketPlayOutEntityTeleport packet = new NPacketPlayOutEntityTeleport();
            packet.read(serializer, Version.V1_21_11);
            assertEquals(35, packet.entityId);
            assertEquals(1.0D, packet.x);
            assertEquals(2.0D, packet.y);
            assertEquals(3.0D, packet.z);
            assertEquals(0x00000100, packet.relativeFlags);
            assertTrue(packet.onGround);
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsModernExplosionHeaderAndOptionalKnockbackPresence() {
        ByteBuffer bytes = ByteBuffer.allocate(24 + 4 + 4 + 1 + 24).order(ByteOrder.BIG_ENDIAN);
        bytes.putDouble(1.0).putDouble(2.0).putDouble(3.0);
        bytes.putFloat(4.0F).putInt(12).put((byte) 1);
        bytes.putDouble(0.25).putDouble(-0.5).putDouble(0.75);
        PacketSerializer serializer = new PacketSerializer(null, bytes.array());
        try {
            NPacketPlayOutExplosion packet = new NPacketPlayOutExplosion();
            packet.read(serializer, Version.V1_21_11);
            assertEquals(1.0D, packet.x);
            assertEquals(2.0D, packet.y);
            assertEquals(3.0D, packet.z);
            assertEquals(4.0D, packet.strength);
            assertEquals(12, packet.blockCount);
            assertEquals(0.25D, packet.vec.getX());
            assertEquals(-0.5D, packet.vec.getY());
            assertEquals(0.75D, packet.vec.getZ());
        } finally {
            serializer.release();
        }
    }

    @Test
    void decodes12111MultiBlockChangeRecordsAsVarInts() {
        long sectionPosition = ((1L & 0x3FFFFFL) << 42)
                | ((-2L & 0x3FFFFFL) << 20)
                | (4L & 0xFFFFFL);
        ByteBuffer bytes = ByteBuffer.allocate(Long.BYTES + 3).order(ByteOrder.BIG_ENDIAN);
        bytes.putLong(sectionPosition);
        bytes.put((byte) 0x01); // one changed block
        bytes.put((byte) 0xB4).put((byte) 0x04); // packed local position/state record
        PacketSerializer serializer = new PacketSerializer(null, bytes.array());
        try {
            NPacketPlayOutMultiBlockChange packet = new NPacketPlayOutMultiBlockChange();
            packet.read(serializer, Version.V1_21_11);
            assertEquals(1L, packet.chunkX);
            assertEquals(4L, packet.chunkY);
            assertEquals(-2L, packet.chunkZ);
            assertEquals(1, packet.blockStateIds.size());
            Map.Entry<BlockPosition, Integer> entry = packet.blockStateIds.entrySet().iterator().next();
            assertEquals(18, entry.getKey().getX());
            assertEquals(67, entry.getKey().getY());
            assertEquals(-28, entry.getKey().getZ());
            assertEquals(0, entry.getValue());
        } finally {
            serializer.release();
        }
    }
}
