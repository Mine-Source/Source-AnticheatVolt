package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import io.netty.handler.codec.DecoderException;

class PacketSerializerTest {


    @Test
    void decodesPackedModernBlockPositionWithSignedCoordinates() {
        long packed = ((-22L & 0x3FFFFFFL) << 38)
                | ((-52L & 0x3FFFFFFL) << 12)
                | (73L & 0xFFFL);
        byte[] payload = java.nio.ByteBuffer.allocate(Long.BYTES).putLong(packed).array();
        PacketSerializer serializer = new PacketSerializer(null, payload);
        try {
            com.sourcevolt.anticheatvolt.api.block.BlockPosition position =
                    serializer.readBlockPosition(com.sourcevolt.anticheatvolt.universal.Version.V1_17);
            assertEquals(-22, position.getX());
            assertEquals(73, position.getY());
            assertEquals(-52, position.getZ());
        } finally {
            serializer.release();
        }
    }


    @Test
    void decodesMinecraft12111BlockBreakAnimationPacketShape() {
        long packed = ((-22L & 0x3FFFFFFL) << 38)
                | ((-52L & 0x3FFFFFFL) << 12)
                | (73L & 0xFFFL);
        byte[] payload = java.nio.ByteBuffer.allocate(1 + 1 + Long.BYTES + 1)
                .put((byte) 0x05) // clientbound block-break-animation packet ID in 1.21.11
                .put((byte) 0x23) // entity ID 35
                .putLong(packed)
                .put((byte) 0x05)
                .array();
        PacketSerializer serializer = new PacketSerializer(null, payload);
        try {
            int packetId = serializer.readVarInt();
            com.sourcevolt.anticheatvolt.api.packets.packet.NPacket packet =
                    com.sourcevolt.anticheatvolt.universal.Version.V1_21_11.getNamedVersion()
                            .getPacket(com.sourcevolt.anticheatvolt.api.packets.PacketDirection.SERVER_TO_CLIENT, packetId);
            assertEquals(com.sourcevolt.anticheatvolt.api.packets.PacketType.Server.BLOCK_BREAK_ANIMATION,
                    packet.getPacketType());
            packet.read(serializer, com.sourcevolt.anticheatvolt.universal.Version.V1_21_11);
            com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutBlockBreakAnimation animation =
                    (com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutBlockBreakAnimation) packet;
            assertEquals(35, animation.entityId);
            assertEquals(-22, animation.pos.getX());
            assertEquals(73, animation.pos.getY());
            assertEquals(-52, animation.pos.getZ());
            assertEquals(5, animation.destroyStage);
        } finally {
            serializer.release();
        }
    }


    @Test
    void decodesSignedUnspecifiedFaceInMinecraft12111BlockDigPacket() {
        long packed = ((1L & 0x3FFFFFFL) << 38)
                | ((-2L & 0x3FFFFFFL) << 12)
                | (64L & 0xFFFL);
        byte[] payload = java.nio.ByteBuffer.allocate(1 + Long.BYTES + 1 + 1)
                .put((byte) 0x00) // START_DIGGING
                .putLong(packed)
                .put((byte) 0xFF) // signed face -1 / SELF
                .put((byte) 0x2A) // sequence 42
                .array();
        PacketSerializer serializer = new PacketSerializer(null, payload);
        try {
            com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig packet =
                    new com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig();
            packet.read(serializer, com.sourcevolt.anticheatvolt.universal.Version.V1_21_11);
            assertEquals(com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig.DigAction.START_DIGGING,
                    packet.action);
            assertEquals(1, packet.pos.getX());
            assertEquals(64, packet.pos.getY());
            assertEquals(-2, packet.pos.getZ());
            assertEquals(com.sourcevolt.anticheatvolt.api.block.BlockFace.SELF, packet.face);
        } finally {
            serializer.release();
        }
    }

    @Test
    void decodesCompactLpVec3VelocityValues() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0xF1, (byte) 0xFF, (byte) 0xFF, (byte) 0xFC, (byte) 0xBF, (byte) 0xFE});
        try {
            com.sourcevolt.anticheatvolt.api.location.Vector vector = serializer.readLpVector();
            assertEquals(0.5D, vector.getX(), 0.0001D);
            assertEquals(-0.25D, vector.getY(), 0.0001D);
            assertEquals(1.0D, vector.getZ(), 0.0001D);
        } finally {
            serializer.release();
        }
    }

    @Test
    void decodesZeroLpVec3FromItsSingleByteRepresentation() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0});
        try {
            com.sourcevolt.anticheatvolt.api.location.Vector vector = serializer.readLpVector();
            assertEquals(0.0D, vector.getX(), 0.0D);
            assertEquals(0.0D, vector.getY(), 0.0D);
            assertEquals(0.0D, vector.getZ(), 0.0D);
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsNetworkNbtWithoutRootNameForMinecraft1202AndNewer() {
        byte[] payload = new byte[] {
                0x0A,
                0x08, 0x00, 0x02, 'i', 'd',
                0x00, 0x04, 't', 'e', 's', 't',
                0x00,
                0x7F
        };
        PacketSerializer serializer = new PacketSerializer(null, payload);
        try {
            com.github.steveice10.opennbt.tag.builtin.CompoundTag tag =
                    serializer.readNBTTag(com.sourcevolt.anticheatvolt.universal.Version.V1_20_2);
            assertEquals("test",
                    ((com.github.steveice10.opennbt.tag.builtin.StringTag) tag.get("id")).getValue());
            assertEquals(0x7F, serializer.readUnsignedByte());
        } finally {
            serializer.release();
        }
    }

    @Test
    void keepsLegacyRootNameForMinecraft120AndOlder() {
        byte[] payload = new byte[] {
                0x0A, 0x00, 0x00,
                0x08, 0x00, 0x02, 'i', 'd',
                0x00, 0x04, 't', 'e', 's', 't',
                0x00,
                0x7F
        };
        PacketSerializer serializer = new PacketSerializer(null, payload);
        try {
            com.github.steveice10.opennbt.tag.builtin.CompoundTag tag =
                    serializer.readNBTTag(com.sourcevolt.anticheatvolt.universal.Version.V1_20);
            assertEquals("test",
                    ((com.github.steveice10.opennbt.tag.builtin.StringTag) tag.get("id")).getValue());
            assertEquals(0x7F, serializer.readUnsignedByte());
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsNullNetworkNbtWithoutConsumingTheNextField() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x00, 0x7F});
        try {
            assertEquals(null, serializer.readNBTTag(com.sourcevolt.anticheatvolt.universal.Version.V1_21_11));
            assertEquals(0x7F, serializer.readUnsignedByte());
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsVarIntsWithinTheProtocolLimit() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) 0xAC, 0x02});
        try {
            assertEquals(300, serializer.readVarInt());
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsNegativeVarIntValues() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x0F});
        try {
            assertEquals(-1, serializer.readVarInt());
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsVarIntsLongerThanFiveBytes() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x10});
        try {
            assertThrows(DecoderException.class, serializer::readVarInt);
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsVarLongOverflow() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80,
                        (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x02});
        try {
            assertThrows(DecoderException.class, serializer::readVarLong);
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsFixedWidthIntegersWithoutDroppingHighBits() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x78, 0x56, 0x34, 0x12});
        try {
            assertEquals(0x12345678, serializer.readInt(4));
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsTruncatedLengthPrefixedArraysBeforeAllocation() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x04, 0x01});
        try {
            assertThrows(DecoderException.class, serializer::readByteArray);
        } finally {
            serializer.release();
        }
    }
    @Test
    void rejectsMalformedUtf8Strings() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x02, (byte) 0xC3, 0x28});
        try {
            assertThrows(DecoderException.class, serializer::readString);
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsTruncatedVarInts() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) 0x80});
        try {
            assertThrows(IndexOutOfBoundsException.class, serializer::readVarInt);
        } finally {
            serializer.release();
        }
    }


    @Test
    void resolvesProtocolSelfFaceWithoutMatchingDiagonalHelpers() {
        assertEquals(com.sourcevolt.anticheatvolt.api.block.BlockFace.SELF,
                com.sourcevolt.anticheatvolt.api.block.BlockFace.getById(-1));
        assertEquals(com.sourcevolt.anticheatvolt.api.block.BlockFace.NORTH,
                com.sourcevolt.anticheatvolt.api.block.BlockFace.getById(2));
    }
}
