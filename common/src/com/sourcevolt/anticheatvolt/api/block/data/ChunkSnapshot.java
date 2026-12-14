package com.sourcevolt.anticheatvolt.api.block.data;

import java.util.Arrays;

/**
 * Immutable, palette-compressed block-state snapshot for one dimension chunk.
 *
 * <p>Coordinates are world block coordinates. State IDs are kept as protocol
 * registry IDs, not reduced to material names, so block properties survive
 * decoding. A snapshot is a decoded payload only; callers must scope it to the
 * viewers that actually received that payload.</p>
 */
public final class ChunkSnapshot {
    private static final int SECTION_BLOCKS = 4096;
    private static final int MAX_SECTIONS = 256;

    private final int chunkX;
    private final int chunkZ;
    private final int minHeight;
    private final int maxHeight;
    private final Section[] sections;

    private ChunkSnapshot(int chunkX, int chunkZ, int minHeight, int maxHeight, Section[] sections) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.sections = sections;
    }

    public int getChunkX() { return chunkX; }
    public int getChunkZ() { return chunkZ; }
    public int getMinHeight() { return minHeight; }
    public int getMaxHeight() { return maxHeight; }
    public int getSectionCount() { return sections.length; }

    /** Returns a global protocol block-state ID, or throws outside this chunk. */
    public int getBlockStateId(int worldX, int worldY, int worldZ) {
        long localXLong = (long) worldX - ((long) chunkX * 16L);
        long localZLong = (long) worldZ - ((long) chunkZ * 16L);
        if (localXLong < 0L || localXLong > 15L || localZLong < 0L || localZLong > 15L) {
            throw new IndexOutOfBoundsException("Block coordinate is outside this chunk snapshot");
        }
        int localX = (int) localXLong;
        int localZ = (int) localZLong;
        if (worldY < minHeight || worldY >= maxHeight) {
            throw new IndexOutOfBoundsException("Block coordinate is outside this chunk snapshot");
        }
        int sectionIndex = (int) (((long) worldY - minHeight) / 16L);
        int localY = Math.floorMod(worldY, 16);
        int packed = (localY << 8) | (localZ << 4) | localX;
        return sections[sectionIndex].stateIdAt(packed);
    }

    /** Approximate retained primitive storage, useful for bounded-cache accounting. */
    public long estimatedStorageBytes() {
        long bytes = 0L;
        for (Section section : sections) {
            bytes += (long) section.paletteStateIds.length * Integer.BYTES;
            bytes += section.bytePaletteIndexes != null
                    ? section.bytePaletteIndexes.length
                    : (long) section.shortPaletteIndexes.length * Short.BYTES;
        }
        return bytes;
    }

    public static Builder builder(int chunkX, int chunkZ, int minHeight, int maxHeight) {
        return new Builder(chunkX, chunkZ, minHeight, maxHeight);
    }

    private static final class Section {
        private final int[] paletteStateIds;
        private final byte[] bytePaletteIndexes;
        private final short[] shortPaletteIndexes;

        private Section(int[] paletteStateIds, byte[] bytePaletteIndexes, short[] shortPaletteIndexes) {
            this.paletteStateIds = paletteStateIds;
            this.bytePaletteIndexes = bytePaletteIndexes;
            this.shortPaletteIndexes = shortPaletteIndexes;
        }

        private int stateIdAt(int packedIndex) {
            int paletteIndex = bytePaletteIndexes != null
                    ? Byte.toUnsignedInt(bytePaletteIndexes[packedIndex])
                    : Short.toUnsignedInt(shortPaletteIndexes[packedIndex]);
            return paletteStateIds[paletteIndex];
        }
    }

    public static final class Builder {
        private final int chunkX;
        private final int chunkZ;
        private final int minHeight;
        private final int maxHeight;
        private final int[][] stateIds;
        private boolean built;

        private Builder(int chunkX, int chunkZ, int minHeight, int maxHeight) {
            long height = (long) maxHeight - minHeight;
            if (minHeight >= maxHeight || Math.floorMod(minHeight, 16) != 0
                    || Math.floorMod(maxHeight, 16) != 0) {
                throw new IllegalArgumentException("Chunk snapshot height must align to 16-block sections");
            }
            long sectionCount = height / 16L;
            if (sectionCount < 1L || sectionCount > MAX_SECTIONS) {
                throw new IllegalArgumentException("Unsupported chunk snapshot section count: " + sectionCount);
            }
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.minHeight = minHeight;
            this.maxHeight = maxHeight;
            int count = (int) sectionCount;
            this.stateIds = new int[count][];
            for (int i = 0; i < count; i++) stateIds[i] = new int[SECTION_BLOCKS];
        }

        public Builder setBlockStateId(int worldX, int worldY, int worldZ, int stateId) {
            ensureMutable();
            long localXLong = (long) worldX - ((long) chunkX * 16L);
            long localZLong = (long) worldZ - ((long) chunkZ * 16L);
            if (localXLong < 0L || localXLong > 15L || localZLong < 0L || localZLong > 15L
                    || worldY < minHeight || worldY >= maxHeight || stateId < 0) {
                throw new IllegalArgumentException("Invalid block coordinate or state ID");
            }
            int localX = (int) localXLong;
            int localZ = (int) localZLong;
            int section = (int) (((long) worldY - minHeight) / 16L);
            int packed = (Math.floorMod(worldY, 16) << 8) | (localZ << 4) | localX;
            stateIds[section][packed] = stateId;
            return this;
        }

        public ChunkSnapshot build() {
            ensureMutable();
            built = true;
            Section[] compressed = new Section[stateIds.length];
            for (int section = 0; section < stateIds.length; section++) {
                // A section has at most 4096 distinct states. A small primitive
                // open-addressed table avoids boxing every state ID and allocating
                // one HashMap node per distinct palette entry during chunk decode.
                final int indexCapacity = 1 << 13;
                final int indexMask = indexCapacity - 1;
                int[] indexKeys = new int[indexCapacity];
                Arrays.fill(indexKeys, -1);
                short[] indexValues = new short[indexCapacity];
                int[] palette = new int[SECTION_BLOCKS];
                short[] packed = new short[SECTION_BLOCKS];
                int paletteSize = 0;
                for (int block = 0; block < SECTION_BLOCKS; block++) {
                    int stateId = stateIds[section][block];
                    int slot = hashStateId(stateId) & indexMask;
                    while (indexKeys[slot] != -1 && indexKeys[slot] != stateId) {
                        slot = (slot + 1) & indexMask;
                    }
                    int paletteIndex;
                    if (indexKeys[slot] == -1) {
                        indexKeys[slot] = stateId;
                        paletteIndex = paletteSize;
                        indexValues[slot] = (short) paletteSize;
                        palette[paletteSize++] = stateId;
                    } else {
                        paletteIndex = Short.toUnsignedInt(indexValues[slot]);
                    }
                    packed[block] = (short) paletteIndex;
                }
                int[] paletteStateIds = Arrays.copyOf(palette, paletteSize);
                if (paletteSize <= 256) {
                    byte[] compactIndexes = new byte[SECTION_BLOCKS];
                    for (int block = 0; block < SECTION_BLOCKS; block++) {
                        compactIndexes[block] = (byte) Short.toUnsignedInt(packed[block]);
                    }
                    compressed[section] = new Section(paletteStateIds, compactIndexes, null);
                } else {
                    compressed[section] = new Section(paletteStateIds, null, packed);
                }
                stateIds[section] = null;
            }
            return new ChunkSnapshot(chunkX, chunkZ, minHeight, maxHeight, compressed);
        }

        private static int hashStateId(int stateId) {
            int hash = stateId;
            hash ^= hash >>> 16;
            hash *= 0x7feb352d;
            hash ^= hash >>> 15;
            hash *= 0x846ca68b;
            return hash ^ (hash >>> 16);
        }

        private void ensureMutable() {
            if (built) throw new IllegalStateException("Chunk snapshot builder has already been consumed");
        }
    }
}
