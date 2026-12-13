package com.sourcevolt.anticheatvolt.api.block.data.reader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSection;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import io.netty.handler.codec.DecoderException;

class ChunkSectionReader1_21_5Test {
    @Test
    void readsSingleValuePalettesWithoutPackedArrayLengths() {
        PacketSerializer writer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        writer.writeShort(1); writer.writeShort(0);
        writer.writeByte(0); writer.writeVarInt(42);
        writer.writeByte(0); writer.writeVarInt(7);
        byte[] bytes = new byte[writer.readableBytes()]; writer.getBytes(0, bytes); writer.release();
        PacketSerializer reader = new PacketSerializer(null, bytes);
        try {
            ChunkSection section = ChunkSectionReader1_21_5.read(reader);
            assertEquals(42, section.getPalette(PaletteType.BLOCKS).idAt(0));
            assertEquals(7, section.getPalette(PaletteType.BIOMES).idAt(0));
            assertEquals(0, reader.readableBytes());
        } finally { reader.release(); }
    }

    @Test
    void readsIndirectBlockPaletteWithFixedPackedArrayLength() {
        PacketSerializer writer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        writer.writeShort(2); writer.writeShort(0);
        writer.writeByte(4); writer.writeVarInt(2); writer.writeVarInt(10); writer.writeVarInt(20);
        writer.writeLong(1L);
        for (int i = 1; i < 256; i++) writer.writeLong(0L);
        writer.writeByte(0); writer.writeVarInt(0);
        byte[] bytes = new byte[writer.readableBytes()]; writer.getBytes(0, bytes); writer.release();
        PacketSerializer reader = new PacketSerializer(null, bytes);
        try {
            ChunkSection section = ChunkSectionReader1_21_5.read(reader);
            assertEquals(20, section.getPalette(PaletteType.BLOCKS).idAt(0));
            assertEquals(10, section.getPalette(PaletteType.BLOCKS).idAt(1));
            assertEquals(0, reader.readableBytes());
        } finally { reader.release(); }
    }

    @Test
    void rejectsTruncatedPackedStorage() {
        PacketSerializer reader = new PacketSerializer(null, new byte[] {0, 1, 0, 0, 4, 2, 10, 20});
        try {
            assertThrows(DecoderException.class, () -> ChunkSectionReader1_21_5.read(reader));
        } finally { reader.release(); }
    }
}
