package com.sourcevolt.anticheatvolt.api.block.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;

class ChunkDataHeightmapTest {
    @Test
    void decodes1215HeightmapMapAndFixedStorageLength() {
        PacketSerializer writer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        writer.writeVarInt(2);
        writer.writeVarInt(1); writer.writeVarInt(37);
        for (int i = 0; i < 37; i++) writer.writeLong(i);
        writer.writeVarInt(4); writer.writeVarInt(37);
        for (int i = 0; i < 37; i++) writer.writeLong(100L + i);
        byte[] bytes = new byte[writer.readableBytes()]; writer.getBytes(0, bytes); writer.release();
        PacketSerializer reader = new PacketSerializer(null, bytes);
        try {
            java.util.HashMap<Integer, long[]> maps = ChunkData.readHeightmaps1_21_5(reader, 384);
            assertEquals(2, maps.size());
            assertEquals(37, maps.get(1).length);
            assertEquals(0L, maps.get(1)[0]);
            assertEquals(100L, maps.get(4)[0]);
            assertEquals(0, reader.readableBytes());
        } finally { reader.release(); }
    }

    @Test
    void rejectsDuplicateTypesAndWrongArrayLength() {
        PacketSerializer duplicate = new PacketSerializer(null, new byte[] {2, 1, 37});
        try {
            assertThrows(io.netty.handler.codec.DecoderException.class,
                    () -> ChunkData.readHeightmaps1_21_5(duplicate, 384));
        } finally { duplicate.release(); }
        PacketSerializer shortArray = new PacketSerializer(null, new byte[] {1, 1, 1, 0});
        try {
            assertThrows(io.netty.handler.codec.DecoderException.class,
                    () -> ChunkData.readHeightmaps1_21_5(shortArray, 384));
        } finally { shortArray.release(); }
    }

    @Test
    void sectionPayloadIsIsolatedWithoutConsumingFollowingBlockEntityCount() {
        PacketSerializer writer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        writer.writeVarInt(3);
        writer.writeBytes(new byte[] { 0x11, 0x22, 0x33 });
        writer.writeVarInt(2);
        byte[] bytes = new byte[writer.readableBytes()];
        writer.getBytes(0, bytes);
        writer.release();

        PacketSerializer parent = new PacketSerializer(null, bytes);
        PacketSerializer sectionData = null;
        try {
            sectionData = ChunkData.readSectionData(parent);
            assertEquals(3, sectionData.readableBytes());
            assertEquals(0x11, sectionData.readUnsignedByte());
            assertEquals(0x22, sectionData.readUnsignedByte());
            assertEquals(0x33, sectionData.readUnsignedByte());
            assertEquals(2, parent.readVarInt(),
                    "block-entity count must remain aligned after section payload");
            assertEquals(0, parent.readableBytes());
        } finally {
            if (sectionData != null) sectionData.release();
            parent.release();
        }
    }

    @Test
    void rejectsTruncatedAndOversizedSectionPayloadLengths() {
        PacketSerializer truncated = new PacketSerializer(null, new byte[] { 4, 1, 2, 3 });
        try {
            assertThrows(io.netty.handler.codec.DecoderException.class,
                    () -> ChunkData.readSectionData(truncated));
        } finally {
            truncated.release();
        }

        PacketSerializer oversized = new PacketSerializer(null, new byte[] {
                (byte) 0x81, (byte) 0x80, (byte) 0x80, 1
        });
        try {
            assertThrows(io.netty.handler.codec.DecoderException.class,
                    () -> ChunkData.readSectionData(oversized));
        } finally {
            oversized.release();
        }
    }
}
