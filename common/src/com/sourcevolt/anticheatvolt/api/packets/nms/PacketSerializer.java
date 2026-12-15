package com.sourcevolt.anticheatvolt.api.packets.nms;

import java.io.DataInput;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.time.Instant;
import java.util.UUID;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.github.steveice10.opennbt.NBTIO;
import com.github.steveice10.opennbt.tag.TagRegistry;
import com.github.steveice10.opennbt.tag.builtin.CompoundTag;
import com.github.steveice10.opennbt.tag.limiter.TagLimiter;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.buffer.UnpooledHeapByteBuf;
import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

public class PacketSerializer extends UnpooledHeapByteBuf {

	private static final int CONTINUE_BIT = 0x80;
	private static final int VALUE_BITS = 0x7F;
	private static final int MAX_ARRAY_LENGTH = 2_097_152;
	private static final int MAX_STRING_LENGTH = 32_767;
	
	static {
		// Sanitize result: this is only to pre-load some class of OpenNBT
		TagRegistry.getClassFor(0);
		new Object2IntOpenHashMap<Object>();
	}

	private final Player player;

	/**
	 * Create new packet serializer.<br>
	 * Prefer use constructor with direct content
	 * 
	 * @param buf actual buffer
	 */
	public PacketSerializer(ByteBuf buf) {
		this(null, buf);
	}

	/**
	 * Create new packet serializer
	 * 
	 * @param p concerned player
	 */
	public PacketSerializer(@Nullable Player p) {
		this(p, new byte[0]);
	}

	/**
	 * Create new packet serializer for the given player
	 * 
	 * @param p   the concerned player
	 * @param buf the used buffer
	 */
	public PacketSerializer(@Nullable Player p, ByteBuf buf) {
		this(p, BufUtils.getBytes(buf));
	}

	public PacketSerializer(@Nullable Player p, byte[] array) {
		this(p, array, Integer.MAX_VALUE);
	}

	public PacketSerializer(@Nullable Player p, byte[] array, int maxLength) {
		super(UnpooledByteBufAllocator.DEFAULT, array, maxLength);
		this.player = p;
	}

	public @Nullable Player getPlayer() {
		return player;
	}

	public int readVarInt() {
		int result = 0;
		for (int byteIndex = 0; byteIndex < 5; byteIndex++) {
			int current = readUnsignedByte();
			if (byteIndex == 4 && (current & 0xF0) != 0) {
				throw new DecoderException("VarInt exceeds 32 bits");
			}
			result |= (current & VALUE_BITS) << (byteIndex * 7);
			if ((current & CONTINUE_BIT) == 0) {
				return result;
			}
		}
		throw new DecoderException("VarInt is longer than 5 bytes");
	}

	public int readInt(int byteAmount) {
		if (byteAmount < 0 || byteAmount > 4) {
			throw new DecoderException("Invalid integer byte count: " + byteAmount);
		}
		if (readableBytes() < byteAmount) {
			throw new DecoderException("Incomplete integer: expected " + byteAmount + " bytes");
		}
		int result = 0;
		for (int i = 0; i < byteAmount; i++) {
			result |= readUnsignedByte() << (i * 8);
		}
		return result;
	}

	public <T extends Enum<T>> T getEnum(Class<T> enumClass) {
		T[] values = enumClass.getEnumConstants();
		if (values == null) {
			throw new DecoderException("Type is not an enum: " + enumClass.getName());
		}
		int ordinal = readVarInt();
		if (ordinal < 0 || ordinal >= values.length) {
			throw new DecoderException("Invalid " + enumClass.getSimpleName() + " ordinal: " + ordinal);
		}
		return values[ordinal];
	}

	public void writeEnum(Enum<?> oenum) {
		writeVarInt(oenum.ordinal());
	}

	public long readVarLong() {
		long result = 0;
		for (int byteIndex = 0; byteIndex < 10; byteIndex++) {
			int current = readUnsignedByte();
			if (byteIndex == 9 && (current & 0xFE) != 0) {
				throw new DecoderException("VarLong exceeds 64 bits");
			}
			result |= (long) (current & VALUE_BITS) << (byteIndex * 7);
			if ((current & CONTINUE_BIT) == 0) {
				return result;
			}
		}
		throw new DecoderException("VarLong is longer than 10 bytes");
	}

	public void write(UUID uuid) {
		writeLong(uuid.getMostSignificantBits());
		writeLong(uuid.getLeastSignificantBits());
	}

	public UUID readUUID() {
		return new UUID(readLong(), readLong());
	}

	public void writeVarInt(int i) {
		while ((i & 0xFFFFFF80) != 0) {
			writeByte(i & VALUE_BITS | CONTINUE_BIT);
			i >>>= 7;
		}
		writeByte(i);
	}

	public void writeVarLong(long i) {
		while ((i & 0xFFFFFFFFFFFFFF80L) != 0L) {
			writeByte((int) (i & VALUE_BITS) | CONTINUE_BIT);
			i >>>= 7L;
		}
		writeByte((int) i);
	}

	public byte[] readAvailableBytes() {
		byte[] b = new byte[readableBytes()];
		readBytes(b);
		return b;
	}

	public Instant readInstant() {
		return Instant.ofEpochMilli(readLong());
	}

	public String readString() {
		return readString(MAX_STRING_LENGTH);
	}

	public String readString(int size) {
		if (size < 0) {
			throw new DecoderException("Maximum string length cannot be negative");
		}
		int length = readVarInt();
		long maxBytes = (long) size * 4L;
		if (length < 0 || length > maxBytes) {
			throw new DecoderException("Encoded string length exceeds maximum allowed (" + length + " > " + maxBytes + ")");
		}
		if (length > readableBytes()) {
			throw new DecoderException("Incomplete encoded string: expected " + length + " bytes, have " + readableBytes());
		}
		byte[] bytes = new byte[length];
		readBytes(bytes);
		final String value;
		try {
			value = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(bytes)).toString();
		} catch (CharacterCodingException malformedUtf8) {
			throw new DecoderException("Malformed UTF-8 string in packet", malformedUtf8);
		}
		if (value.length() > size) {
			throw new DecoderException("Decoded string length exceeds maximum allowed (" + value.length() + " > " + size + ")");
		}
		return value;
	}

	public void writeString(String s) {
		byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
		writeVarInt(bytes.length);
		writeBytes(bytes);
	}

	/**
	 * Read NBT tag
	 * 
	 * @return compound tag or null
	 */
	public CompoundTag readNBTTag() {
		Version version = player == null ? currentServerVersion() : player.getPlayerVersion();
		return readNBTTag(version);
	}

	private static Version currentServerVersion() {
		try {
			return Version.getVersion();
		} catch (RuntimeException unavailableAdapter) {
			return Version.V1_21_11;
		}
	}

	CompoundTag readNBTTag(Version version) {
		int startIndex = readerIndex();
		byte first = readByte();
		if (first == 0) return null;
		try {
			if (version != null && version.isNewerOrEquals(Version.V1_20_2)) {
				// Java network NBT dropped the root compound name in protocol 764
				// (1.20.2). OpenNBT's disk-format reader still expects that name,
				// so inject an empty root name without consuming the next packet field.
				DataInputStream networkNbt = new DataInputStream(new SequenceInputStream(
						new ByteArrayInputStream(new byte[] { first, 0, 0 }),
						new ByteBufInputStream(this)));
				return NBTIO.readTag((DataInput) networkNbt, TagLimiter.create(2_097_152, 512));
			}
			readerIndex(startIndex);
			return NBTIO.readTag((DataInput) new ByteBufInputStream(this), TagLimiter.create(2_097_152, 512));
		} catch (IOException malformedNbt) {
			throw new DecoderException("Malformed or oversized NBT payload", malformedNbt);
		}
	}
	
	@Deprecated
	public ItemStack readItemStack() {
		return readItemStack(Version.V1_8);
	}

	/**
	 * Read item stack according to given version<br>
	 * WARN: This will always return null, it just pass through bytes
	 * 
	 * @param version the version
	 * @return null
	 */
	public ItemStack readItemStack(Version version) {
		if(version.isNewerOrEquals(Version.V1_15)) {
			if(!readBoolean())
				return null;
		} else {
			if (readShort() < 0)
				return null;
		}
		readByte(); // amount
		readShort(); // data
		readNBTTag(version); // just read things but not take in count yet
		return null;
	}

	public BlockPosition readChunkSectionPosition() {
		long l = readLong();
		long sectionX = l >> 42;
		long sectionY = l << 44 >> 44;
		long sectionZ = l << 22 >> 42;
		return new BlockPosition((int) sectionX, (int) sectionY, (int) sectionZ);
	}

	public BlockPosition readBlockPosition(Version version) {
		return version.isNewerOrEquals(Version.V1_17) ? readBlockPositionNew() : readBlockPositionOld();
	}

	private BlockPosition readBlockPositionNew() {
		long value = readLong();
		int x = (int) (value >> 38);
		int y = (int) (value << 52 >> 52);
		int z = (int) (value << 26 >> 38);
		return new BlockPosition(x, y, z);
	}

	private BlockPosition readBlockPositionOld() {
		long value = readLong();
		int x = (int) (value >> 38);
		int y = (int) (value << 26 >> 52);
		int z = (int) (value << 38 >> 38);
		return new BlockPosition(x, y, z);
	}

	public BlockPosition readBlockPositionShort() {
		long value = readShort();
		int x = (int) (value >> 38);
		int y = (int) (value << 26 >> 52);
		int z = (int) (value << 38 >> 38);
		return new BlockPosition(x, y, z);
	}

	public Vector readDoubleVector() {
		return new Vector(readDouble(), readDouble(), readDouble());
	}

	public Vector readVector() {
		return new Vector(readFloat(), readFloat(), readFloat());
	}

	public Vector readShortVector() {
		return new Vector(readShort(), readShort(), readShort());
	}

	/**
	 * Reads the compact 48-bit lpVec3 format used by modern clientbound
	 * velocity packets (Minecraft 1.21.11+).
	 */
	public Vector readLpVector() {
		int first = readUnsignedByte();
		if (first == 0) {
			return new Vector(0.0D, 0.0D, 0.0D);
		}
		int second = readUnsignedByte();
		long high = ((long) readUnsignedByte() << 24)
				| ((long) readUnsignedByte() << 16)
				| ((long) readUnsignedByte() << 8)
				| (long) readUnsignedByte();
		long packed = (high << 16) | ((long) second << 8) | first;
		int scale = first & 0x03;
		if ((first & 0x04) != 0) {
			int continuation = readVarInt();
			if (continuation < 0 || continuation > 1_000_000) {
				throw new DecoderException("Invalid lpVec3 scale continuation: " + continuation);
			}
			scale = continuation * 4 + scale;
		}
		return new Vector(unpackLpComponent(packed, 3) * scale,
				unpackLpComponent(packed, 18) * scale,
				unpackLpComponent(packed, 33) * scale);
	}

	private static double unpackLpComponent(long packed, int shift) {
		long quantized = (packed >>> shift) & 0x7FFFL;
		quantized = Math.min(quantized, 32_766L);
		return (quantized * 2.0D) / 32_766.0D - 1.0D;
	}

	public long[] readLongArray() {
		return readLongArray(MAX_ARRAY_LENGTH / Long.BYTES);
	}

	public long[] readLongArray(int maxSize) {
		int length = readVarInt();
		if (length < 0 || length > maxSize || length > MAX_ARRAY_LENGTH / Long.BYTES)
			throw new DecoderException("Invalid long array length: " + length);
		if ((long) length * Long.BYTES > readableBytes())
			throw new DecoderException("Incomplete long array: " + length + " entries requested");
		long[] longs = new long[length];
		for (int i = 0; i < length; i++) {
			longs[i] = readLong();
		}
		return longs;
	}

	public byte[] readByteArray() {
		return readByteArray(MAX_ARRAY_LENGTH);
	}

	public byte[] readByteArray(int maxSize) {
		int length = readVarInt();
		if (length < 0 || length > maxSize || length > MAX_ARRAY_LENGTH)
			throw new DecoderException("Invalid byte array length: " + length);
		if (length > readableBytes())
			throw new DecoderException("Incomplete byte array: expected " + length + " bytes, have " + readableBytes());
		byte[] bytes = new byte[length];
		readBytes(bytes);
		return bytes;
	}

	public void writeByteArray(byte[] bytes) {
		writeVarInt(bytes.length);
		writeBytes(bytes);
	}
}
