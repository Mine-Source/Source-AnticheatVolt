package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import io.netty.handler.codec.DecoderException;

class PacketSerializerTest {

    @Test
    void readsVarIntsWithinTheProtocolLimit() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) 0xAC, 0x02});
        try {
            assertEquals(300, serializer.readVarInt());
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsNegativeVarIntValues() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x0F});
        try {
            assertEquals(-1, serializer.readVarInt());
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsVarIntsLongerThanFiveBytes() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x10});
        try {
            assertThrows(DecoderException.class, serializer::readVarInt);
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsVarLongOverflow() {
        PacketSerializer serializer = new PacketSerializer(null,
                new byte[] {(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80,
                        (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x02});
        try {
            assertThrows(DecoderException.class, serializer::readVarLong);
        } finally {
            serializer.release();
        }
    }

    @Test
    void readsFixedWidthIntegersWithoutDroppingHighBits() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x78, 0x56, 0x34, 0x12});
        try {
            assertEquals(0x12345678, serializer.readInt(4));
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsTruncatedLengthPrefixedArraysBeforeAllocation() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x04, 0x01});
        try {
            assertThrows(DecoderException.class, serializer::readByteArray);
        } finally {
            serializer.release();
        }
    }
    @Test
    void rejectsMalformedUtf8Strings() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {0x02, (byte) 0xC3, 0x28});
        try {
            assertThrows(DecoderException.class, serializer::readString);
        } finally {
            serializer.release();
        }
    }

    @Test
    void rejectsTruncatedVarInts() {
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) 0x80});
        try {
            assertThrows(IndexOutOfBoundsException.class, serializer::readVarInt);
        } finally {
            serializer.release();
        }
    }

}
