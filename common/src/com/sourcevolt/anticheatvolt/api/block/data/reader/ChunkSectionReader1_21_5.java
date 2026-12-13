package com.sourcevolt.anticheatvolt.api.block.data.reader;

import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSection;
import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSectionImpl;
import com.sourcevolt.anticheatvolt.api.block.palette.Palette;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteImpl;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import io.netty.handler.codec.DecoderException;

/** Decoder for the 1.21.5+ chunk-section format (fluid count; unprefixed packed arrays). */
public final class ChunkSectionReader1_21_5 {
    private ChunkSectionReader1_21_5() {}

    public static ChunkSection read(PacketSerializer serializer) {
        ChunkSection section = new ChunkSectionImpl();
        int nonAirBlocks = serializer.readUnsignedShort();
        int fluidCount = serializer.readUnsignedShort();
        if (nonAirBlocks > ChunkSection.SIZE || fluidCount > ChunkSection.SIZE) {
            throw new DecoderException("Invalid chunk section block/fluid count");
        }
        section.setNonAirBlocksCount((short) nonAirBlocks);
        section.setPalette(PaletteType.BLOCKS, readPalette(PaletteType.BLOCKS, serializer));
        section.setPalette(PaletteType.BIOMES, readPalette(PaletteType.BIOMES, serializer));
        return section;
    }

    private static Palette readPalette(PaletteType type, PacketSerializer serializer) {
        int bits = serializer.readUnsignedByte();
        if (bits == 0) {
            PaletteImpl palette = new PaletteImpl(type.size(), 1);
            palette.addId(serializer.readVarInt());
            return palette;
        }
        int minIndirectBits = type == PaletteType.BLOCKS ? 4 : 1;
        int maxIndirectBits = type.highestBitsPerValue();
        if (bits < minIndirectBits || bits > 31) {
            throw new DecoderException("Invalid " + type + " bits per value: " + bits);
        }
        boolean indirect = bits <= maxIndirectBits;
        PaletteImpl palette;
        if (indirect) {
            int length = serializer.readVarInt();
            if (length < 1 || length > type.size() || length > (1 << bits)) {
                throw new DecoderException("Invalid " + type + " palette length: " + length);
            }
            palette = new PaletteImpl(type.size(), length);
            for (int i = 0; i < length; i++) palette.addId(serializer.readVarInt());
        } else {
            palette = new PaletteImpl(type.size());
        }
        int valuesPerLong = Long.SIZE / bits;
        int longCount = (type.size() + valuesPerLong - 1) / valuesPerLong;
        if ((long) longCount * Long.BYTES > serializer.readableBytes()) {
            throw new DecoderException("Truncated " + type + " packed palette data");
        }
        long[] values = new long[longCount];
        for (int i = 0; i < longCount; i++) values[i] = serializer.readLong();
        ChunkSectionReaderUtils.iterateCompactArrayWithPadding(bits, type.size(), values,
                indirect ? palette::setPaletteIndexAt : palette::setIdAt);
        return palette;
    }
}
