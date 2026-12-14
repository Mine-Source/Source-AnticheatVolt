/*
 * This file is part of ViaVersion - https://github.com/ViaVersion/ViaVersion
 * Copyright (C) 2016-2022 ViaVersion and contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.sourcevolt.anticheatvolt.api.block.data.reader;

import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSection;
import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSectionImpl;
import com.sourcevolt.anticheatvolt.api.block.palette.Palette;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteImpl;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * Source: https://github.com/ViaVersion/ViaVersion/blob/master/api/src/main/java/com/viaversion/viaversion/api/type/types/version/ChunkSectionType1_18.java
 */
public class ChunkSectionReader1_18 {

	private static final int GLOBAL_PALETTE_BITS = 15;
	
	public static ChunkSection read(PacketSerializer serializer, Version version) {
        final ChunkSection chunkSection = new ChunkSectionImpl();
        chunkSection.setNonAirBlocksCount(serializer.readShort());
        chunkSection.setPalette(PaletteType.BLOCKS, readPalette(PaletteType.BLOCKS, serializer, version));
        chunkSection.setPalette(PaletteType.BIOMES, readPalette(PaletteType.BIOMES, serializer, version));
        return chunkSection;
	}

	private static Palette readPalette(PaletteType type, PacketSerializer serializer, Version version) {
    	final int originalBitsPerValue = serializer.readByte();
        int bitsPerValue = originalBitsPerValue;

        PaletteImpl palette;
        if (bitsPerValue == 0) {
            // Single value storage
            palette = new PaletteImpl(type.size(), 1, true);
            palette.addId(serializer.readVarInt());
            serializer.readLongArray(); // Just eat it if not empty - thanks, Hypixel
            return palette;
        }

        if (bitsPerValue < 0 || bitsPerValue > type.highestBitsPerValue()) {
            bitsPerValue = GLOBAL_PALETTE_BITS;
        } else if (type == PaletteType.BLOCKS && bitsPerValue < 4) {
            bitsPerValue = 4; // Linear block palette values are always 4 bits
        }

        // Read palette
        if (bitsPerValue != GLOBAL_PALETTE_BITS) {
            final int paletteLength = serializer.readVarInt();
            validatePaletteLength(type, bitsPerValue, paletteLength);
            palette = new PaletteImpl(type.size(), paletteLength, true);
            for (int i = 0; i < paletteLength; i++) {
                palette.addId(serializer.readVarInt());
            }
        } else {
            palette = new PaletteImpl(type.size());
        }

        // Read values. A short/empty array must never become a seemingly valid
        // palette full of default indices; that would create a false world baseline.
        final long[] values = serializer.readLongArray();
        validatePackedArrayLength(type, bitsPerValue, values.length);
        ChunkSectionReaderUtils.iterateCompactArrayWithPadding(bitsPerValue, type.size(), values,
                bitsPerValue == GLOBAL_PALETTE_BITS ? palette::setIdAt : palette::setPaletteIndexAt);
        return palette;
    }

    static void validatePaletteLength(PaletteType type, int bitsPerValue, int paletteLength) {
        if (paletteLength < 1 || paletteLength > type.size()
                || paletteLength > (1 << bitsPerValue)) {
            throw new io.netty.handler.codec.DecoderException(
                    "Invalid " + type + " palette length: " + paletteLength);
        }
    }

    static void validatePackedArrayLength(PaletteType type, int bitsPerValue, int actualLength) {
        if (bitsPerValue <= 0 || bitsPerValue > GLOBAL_PALETTE_BITS) {
            throw new io.netty.handler.codec.DecoderException("Invalid palette bits per value: " + bitsPerValue);
        }
        int valuesPerLong = 64 / bitsPerValue;
        int expectedLength = (type.size() + valuesPerLong - 1) / valuesPerLong;
        if (actualLength != expectedLength) {
            throw new io.netty.handler.codec.DecoderException(
                    "Invalid " + type + " packed palette length: " + actualLength
                            + " (expected " + expectedLength + ")");
        }
    }

}
