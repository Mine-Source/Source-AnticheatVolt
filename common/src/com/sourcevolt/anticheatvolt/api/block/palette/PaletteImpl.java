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
package com.sourcevolt.anticheatvolt.api.block.palette;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Palette storage with compact packet-decoded indirect indices. */
public class PaletteImpl implements Palette {
    private final List<Integer> palette;
    private final HashMap<Integer, Integer> inversePalette;
    private final int[] values;
    private final byte[] byteValues;
    private final short[] shortValues;
    private final int sizeBits;

    public PaletteImpl(final int valuesLength) { this(valuesLength, 8); }
    public PaletteImpl(final int valuesLength, final int expectedPaletteLength) {
        this(valuesLength, expectedPaletteLength, false);
    }

    /**
     * Compact mode is for wire-decoded indirect palettes: indices arrive
     * pre-resolved, so an inverse map is unnecessary.
     */
    public PaletteImpl(final int valuesLength, final int expectedPaletteLength, final boolean compactIndexes) {
        if (valuesLength <= 0 || expectedPaletteLength < 1) throw new IllegalArgumentException("Invalid palette dimensions");
        sizeBits = Integer.numberOfTrailingZeros(valuesLength) / 3;
        palette = new ArrayList<>(expectedPaletteLength);
        if (compactIndexes && expectedPaletteLength <= 256) {
            byteValues = new byte[valuesLength]; shortValues = null; values = null; inversePalette = null;
        } else if (compactIndexes && expectedPaletteLength <= 65_536) {
            byteValues = null; shortValues = new short[valuesLength]; values = null; inversePalette = null;
        } else {
            byteValues = null; shortValues = null; values = new int[valuesLength];
            inversePalette = new HashMap<>(expectedPaletteLength);
        }
    }

    @Override public int index(final int x, final int y, final int z) {
        return (y << sizeBits | z) << sizeBits | x;
    }
    @Override public int idAt(final int sectionCoordinate) { return palette.get(paletteIndexAt(sectionCoordinate)); }
    @Override public void setIdAt(final int sectionCoordinate, final int id) {
        int index = inversePalette == null ? palette.indexOf(id) : inversePalette.getOrDefault(id, -1);
        if (index == -1) {
            index = palette.size(); palette.add(id);
            if (inversePalette != null) inversePalette.put(id, index);
        }
        setPaletteIndexAt(sectionCoordinate, index);
    }
    @Override public int paletteIndexAt(final int packedCoordinate) {
        if (byteValues != null) return byteValues[packedCoordinate] & 0xFF;
        if (shortValues != null) return shortValues[packedCoordinate] & 0xFFFF;
        return values[packedCoordinate];
    }
    @Override public void setPaletteIndexAt(final int sectionCoordinate, final int index) {
        if (byteValues != null) byteValues[sectionCoordinate] = (byte) index;
        else if (shortValues != null) shortValues[sectionCoordinate] = (short) index;
        else values[sectionCoordinate] = index;
    }
    @Override public int size() { return palette.size(); }
    @Override public int idByIndex(final int index) { return palette.get(index); }
    @Override public void setIdByIndex(final int index, final int id) {
        final int oldId = palette.set(index, id);
        if (oldId == id || inversePalette == null) return;
        inversePalette.put(id, index);
        if (inversePalette.getOrDefault(oldId, -1) == index) {
            inversePalette.remove(oldId);
            for (int i = 0; i < palette.size(); i++) if (palette.get(i) == oldId) { inversePalette.put(oldId, i); break; }
        }
    }
    @Override public void replaceId(final int oldId, final int newId) {
        if (inversePalette != null) {
            final Integer index = inversePalette.remove(oldId);
            if (index == null) return;
            inversePalette.put(newId, index);
        }
        for (int i = 0; i < palette.size(); i++) if (palette.get(i) == oldId) palette.set(i, newId);
    }
    @Override public void addId(final int id) {
        int index = palette.size(); palette.add(id);
        if (inversePalette != null) inversePalette.put(id, index);
    }
    @Override public void clear() {
        palette.clear();
        if (inversePalette != null) inversePalette.clear();
    }
    @Override public int valuesLength() {
        return values != null ? values.length : byteValues != null ? byteValues.length : shortValues.length;
    }

    @Override public int[] getValues() {
        if (values != null) return values;
        int[] expanded = new int[byteValues != null ? byteValues.length : shortValues.length];
        for (int i = 0; i < expanded.length; i++) expanded[i] = paletteIndexAt(i);
        return expanded;
    }
}
