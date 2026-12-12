package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.Random;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.universal.Version;

import org.junit.jupiter.api.Test;

import io.netty.handler.codec.DecoderException;

/**
 * Seeded malformed-input smoke fuzzing for bounded packet primitive readers.
 * Failures are reproducible from the seed printed in the assertion message.
 */
class PacketSerializerFuzzTest {

    @Test
    void seededMalformed12111PacketBodiesStayInsideDecoderBoundary() {
        final long seed = 0x4D435F3132313131L;
        Random random = new Random(seed);
        Version version = Version.V1_21_11;
        NamedVersion registry = version.getNamedVersion();
        List<PacketType> packetTypes = List.of(
                PacketType.Client.PLAYER_INPUT,
                PacketType.Client.BLOCK_PLACE,
                PacketType.Client.USE_ITEM,
                PacketType.Server.BLOCK_CHANGED_ACK,
                PacketType.Server.BLOCK_BREAK_ANIMATION,
                PacketType.Server.BLOCK_CHANGE,
                PacketType.Server.MULTI_BLOCK_CHANGE,
                PacketType.Server.ENTITY_VELOCITY,
                PacketType.Server.ENTITY_POSITION_SYNC,
                PacketType.Server.ENTITY_TELEPORT,
                PacketType.Server.EXPLOSION);

        for (int sample = 0; sample < 5_000; sample++) {
            PacketType type = packetTypes.get(random.nextInt(packetTypes.size()));
            PacketDirection direction = type.getDirection();
            int packetId = registry.getPacketId(type);
            byte[] payload = new byte[random.nextInt(65)];
            random.nextBytes(payload);
            PacketSerializer serializer = new PacketSerializer(null, payload);
            try {
                final NPacket packet = registry.getPacket(direction, packetId);
                assertDoesNotThrow(() -> {
                    try {
                        packet.read(serializer, version);
                    } catch (DecoderException | IndexOutOfBoundsException | IllegalArgumentException expectedMalformedPacket) {
                        // Truncated, invalid or structurally incomplete data is expected.
                    }
                }, "seed=" + seed + " sample=" + sample + " packet=" + type + " id=" + packetId);
            } finally {
                serializer.release();
            }
        }
    }

    @Test
    void arbitraryShortPayloadsNeverEscapeExpectedDecodeFailures() {
        final long seed = 0x5041434B45544655L;
        Random random = new Random(seed);

        for (int sample = 0; sample < 10_000; sample++) {
            byte[] payload = new byte[random.nextInt(33)];
            random.nextBytes(payload);

            for (int operation = 0; operation < 5; operation++) {
                PacketSerializer serializer = new PacketSerializer(null, payload.clone());
                try {
                    final int selected = operation;
                    assertDoesNotThrow(() -> {
                        try {
                            switch (selected) {
                                case 0 -> serializer.readVarInt();
                                case 1 -> serializer.readVarLong();
                                case 2 -> serializer.readString(64);
                                case 3 -> serializer.readLongArray(64);
                                case 4 -> serializer.readLpVector();
                                default -> throw new AssertionError("Unknown fuzz operation");
                            }
                        } catch (DecoderException | IndexOutOfBoundsException expectedMalformedInput) {
                            // Malformed or truncated protocol data is an expected outcome.
                        }
                    }, "seed=" + seed + " sample=" + sample + " operation=" + operation);
                } finally {
                    serializer.release();
                }
            }
        }
    }
}
