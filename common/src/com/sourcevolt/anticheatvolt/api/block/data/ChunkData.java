package com.sourcevolt.anticheatvolt.api.block.data;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSection;
import com.sourcevolt.anticheatvolt.api.block.data.reader.ChunkSectionReader1_16;
import com.sourcevolt.anticheatvolt.api.block.data.reader.ChunkSectionReader1_18;
import com.sourcevolt.anticheatvolt.api.block.data.reader.ChunkSectionReader1_21_5;
import com.sourcevolt.anticheatvolt.api.block.data.reader.ChunkSectionReader1_8;
import com.sourcevolt.anticheatvolt.api.block.palette.Palette;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteType;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.packets.nms.NamedVersion;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;

public class ChunkData {

	public int chunkX, chunkZ;
	/**
	 * Appear with chunk remap (since 1.16)
	 */
	public Object heightmaps;
	/** Legacy per-block material projection. Prefer the exact, compact snapshot for modern chunks. */
	public HashMap<BlockPosition, Material> blocks = new HashMap<>();
	/** Complete protocol block-state IDs decoded from modern chunk payloads. */
	private ChunkSnapshot chunkSnapshot;

	public ChunkSnapshot getChunkSnapshot() {
		return chunkSnapshot;
	}
	/**
	 * This field seems to don't be present for 1.8
	 */
	public HashMap<BlockPosition, Material> blockEntites = new HashMap<>();
	
	private PacketSerializer serializer;
	private Version version;
	private final boolean captureMaterialMap;
	
	public ChunkData(PacketSerializer serializer, Version version) {
		this(serializer, version, true);
	}

	/** Allows modern packet observers to skip the redundant per-block material map. */
	public ChunkData(PacketSerializer serializer, Version version, boolean captureMaterialMap) {
		this.serializer = serializer;
		this.version = version;
		this.captureMaterialMap = captureMaterialMap;
	}

	public void read() {
		this.chunkX = serializer.readInt();
		this.chunkZ = serializer.readInt();
		if (version.isNewerOrEquals(Version.V1_18)) {
			read1_18();
		} else if (version.isNewerOrEquals(Version.V1_16)) { // for 1.16 & 1.17
			read1_16();
		} else if (version.isNewerOrEquals(Version.V1_13)) {
			read1_13();
		} else if (version.isNewerOrEquals(Version.V1_9)) {
			read1_9();
		} else { // for older versions
			read1_8(); // should check for world environment
		}
	}

	private void readBlockEntities() {
		int amountEntites = serializer.readVarInt();
		for (int i = 0; i < amountEntites; i++) {
			byte xz = serializer.readByte();
			short y = serializer.readShort();
			int blockType = serializer.readVarInt();
			try {
				/* Object nbt = */serializer.readNBTTag();
			} catch (Exception e) {
				Adapter.getAdapter().debug(Debug.BEHAVIOR, "Failed to read NBT: " + e.getMessage());
				return;
			}
			blockEntites.put(new BlockPosition((chunkX * 16) + ((xz >> 4) & 0xF), y, (chunkZ * 16) + (xz & 0xF)), version.getNamedVersion().getMaterialForEntityBlock(blockType));
		}
	}

	private void read1_18() {
		NamedVersion nv = version.getNamedVersion();
		this.heightmaps = readHeightmaps();

		// The 1.18+ chunk packet carries every section in the active dimension.
		// Never assume the old 0..255 / sixteen-section world height.
		com.sourcevolt.anticheatvolt.api.entity.Player player = serializer.getPlayer();
		if (player == null || player.getWorld() == null) {
			throw new io.netty.handler.codec.DecoderException(
					"Cannot decode modern chunk data without the receiving player's dimension");
		}
		int minHeight = player.getWorld().getMinHeight();
		int maxHeight = player.getWorld().getMaxHeight();
		int sectionCount = sectionCount(minHeight, maxHeight);
		ChunkSnapshot.Builder snapshot = ChunkSnapshot.builder(chunkX, chunkZ, minHeight, maxHeight);
		// 1.21.5 changes the heightmap and section palette encodings, but
		// the chunk section payload is still length-prefixed. Keep it isolated
		// so section parsing cannot consume the following block-entity count.
		PacketSerializer sectionsBuf = readSectionData(serializer);
		try {
			for (int sectionIndex = 0; sectionIndex < sectionCount; sectionIndex++) {
				if (!sectionsBuf.isReadable()) {
					throw new io.netty.handler.codec.DecoderException("Truncated modern chunk section payload");
				}
				ChunkSection section = version.isNewerOrEquals(Version.V1_21_5)
						? ChunkSectionReader1_21_5.read(sectionsBuf)
						: ChunkSectionReader1_18.read(sectionsBuf, version);
				Palette palette = section.getPalette(PaletteType.BLOCKS);
				if (palette == null || palette.getValues().length != ChunkSection.SIZE) {
					throw new io.netty.handler.codec.DecoderException("Invalid modern chunk block palette");
				}
				int sectionY = Math.floorDiv(minHeight, 16) + sectionIndex;
				// Validate each distinct state once, then copy the protocol palette
				// directly into the immutable snapshot. This avoids expanding and
				// recompressing 4096 IDs through a second HashMap per section.
				for (int paletteIndex = 0; paletteIndex < palette.size(); paletteIndex++) {
					int blockStateId = palette.idByIndex(paletteIndex);
					if (!nv.hasMaterialStateId(blockStateId)) {
						throw new io.netty.handler.codec.DecoderException(
								"Unknown block-state ID in modern chunk palette: " + blockStateId);
					}
				}
				snapshot.setSectionPalette(sectionIndex, palette);
				if (captureMaterialMap) {
					for (int index = 0; index < ChunkSection.SIZE; index++) {
						int x = ChunkSection.xFromIndex(index);
						int y = ChunkSection.yFromIndex(index) + (sectionY * 16);
						int z = ChunkSection.zFromIndex(index);
						int blockStateId = palette.idAt(index);
						int worldX = x + (chunkX * 16);
						int worldZ = z + (chunkZ * 16);
						blocks.put(new BlockPosition(worldX, y, worldZ), nv.getMaterial(blockStateId));
					}
				}
			}
			if (sectionsBuf.isReadable()) {
				throw new io.netty.handler.codec.DecoderException("Unexpected bytes after modern chunk sections");
			}
			chunkSnapshot = snapshot.build();
		} finally {
			sectionsBuf.release();
		}
		readBlockEntities();
	}

	private Object readHeightmaps() {
        if (!version.isNewerOrEquals(Version.V1_21_5)) return serializer.readNBTTag();
        com.sourcevolt.anticheatvolt.api.entity.Player player = serializer.getPlayer();
        if (player == null || player.getWorld() == null) {
            throw new io.netty.handler.codec.DecoderException(
                    "Cannot decode modern chunk heightmaps without the receiving player's dimension");
        }
        int worldHeight = player.getWorld().getMaxHeight() - player.getWorld().getMinHeight();
        return readHeightmaps1_21_5(serializer, worldHeight);
    }

    static PacketSerializer readSectionData(PacketSerializer serializer) {
        int sectionDataLength = serializer.readVarInt();
        if (sectionDataLength < 0 || sectionDataLength > 2_097_152
                || sectionDataLength > serializer.readableBytes()) {
            throw new io.netty.handler.codec.DecoderException("Invalid modern chunk section payload length");
        }
        byte[] sectionData = new byte[sectionDataLength];
        serializer.readBytes(sectionData);
        return new PacketSerializer(serializer.getPlayer(), sectionData);
    }

    static HashMap<Integer, long[]> readHeightmaps1_21_5(PacketSerializer serializer, int worldHeight) {
        if (worldHeight <= 0) throw new io.netty.handler.codec.DecoderException("Invalid world height for chunk heightmaps");
        int count = serializer.readVarInt();
        if (count < 0 || count > 16) throw new io.netty.handler.codec.DecoderException("Invalid chunk heightmap count: " + count);
        int bitsPerEntry = 32 - Integer.numberOfLeadingZeros(worldHeight);
        int entriesPerLong = Long.SIZE / bitsPerEntry;
        int expectedLongCount = (256 + entriesPerLong - 1) / entriesPerLong;
        HashMap<Integer, long[]> decoded = new HashMap<>();
        for (int i = 0; i < count; i++) {
            int type = serializer.readVarInt();
            if (type < 0 || type > 255 || decoded.containsKey(type)) {
                throw new io.netty.handler.codec.DecoderException("Invalid or duplicate chunk heightmap type: " + type);
            }
            long[] values = serializer.readLongArray(expectedLongCount);
            if (values.length != expectedLongCount) {
                throw new io.netty.handler.codec.DecoderException("Invalid chunk heightmap storage length: "
                        + values.length + " (expected " + expectedLongCount + ")");
            }
            decoded.put(type, values);
        }
        return decoded;
    }

    static int sectionCount(int minHeight, int maxHeight) {
		if (minHeight >= maxHeight || Math.floorMod(minHeight, 16) != 0
				|| Math.floorMod(maxHeight, 16) != 0) {
			throw new IllegalArgumentException("Dimension height must be a positive multiple of 16");
		}
		long count = ((long) maxHeight - minHeight) / 16L;
		if (count < 1L || count > 256L) {
			throw new IllegalArgumentException("Unsupported dimension section count: " + count);
		}
		return (int) count;
	}

	private void read1_16() {
		boolean fullChunk = serializer.readBoolean();
		serializer.readBoolean(); // ignore old light
		int primaryBitmask = serializer.readVarInt();
		this.heightmaps = serializer.readNBTTag();

		
		if (fullChunk) {
			int[] biomeData = new int[1024];
			for (int i = 0; i < 1024; i++) {
				biomeData[i] = serializer.readInt();
			}
		}
		serializer.readVarInt(); // data size

		for (int i = 0; i < 16; i++) {
			if ((primaryBitmask & (1 << i)) == 0)
				continue; // Section not set

			short nonAirBlocksCount = serializer.readShort();
			ChunkSection section = ChunkSectionReader1_16.read(serializer, version);
			section.setNonAirBlocksCount(nonAirBlocksCount);
			// section.forBlocks(chunkX, i, chunkZ, (pos, id) -> blocks.put(pos,
			// nv.getMaterial(id)));
		}
		readBlockEntities();
	}

	private void read1_13() {

	}

	private void read1_9() {

	}

	public void read1_8() {
		boolean fullChunk = serializer.readBoolean();
		int bitmask = serializer.readUnsignedShort();
		int dataLength = serializer.readVarInt();
		byte[] data = new byte[dataLength];
		serializer.readBytes(data);
		if (fullChunk && bitmask == 0)
			return;
		deserializer1_8(true, data, bitmask, fullChunk);
	}
	
	public void deserializer1_8(boolean skyLight, byte[] data, int bitmask, boolean fullChunk) {
		PacketSerializer input = new PacketSerializer(serializer.getPlayer(), data);

		NamedVersion nv = version.getNamedVersion();
		// Read blocks
		for (int i = 0; i < 16; i++) {
			if ((bitmask & 1 << i) == 0)
				continue;
			ChunkSection section = ChunkSectionReader1_8.read(input, version);
			int[] values = section.getPalette(PaletteType.BLOCKS).getValues();
			for (int j = 0; j < values.length; j++) {
				int x = j % 16, y = j / 256, z = j / 16 % 16;
				blocks.put(new BlockPosition(x + (chunkX * 16), y + (i * 16), z + (chunkZ * 16)), nv.getMaterial(values[j]));
			}
		}

		// Read block light

		/*for (int i = 0; i < sections.length; i++) {
			if ((bitmask & 1 << i) == 0)
				continue;
			sections[i].getLight().readBlockLight(input.getBuf());
		}

		// Read sky light
		if (skyLight) {
			for (int i = 0; i < sections.length; i++) {
				if ((bitmask & 1 << i) == 0)
					continue;
				sections[i].getLight().readSkyLight(input.getBuf());
			}
		}

		// Read biome data
		if (fullChunk) {
			for (int i = 0; i < 256; i++) {
				input.readUnsignedByte();
			}
		}
		input.release();*/

	}
}
