package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.Random;

import org.junit.jupiter.api.Test;

import io.netty.handler.codec.DecoderException;

/**
 * Seeded malformed-input smoke fuzzing for bounded packet primitive readers.
 * Failures are reproducible from the seed printed in the assertion message.
 */
class PacketSerializerFuzzTest {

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
