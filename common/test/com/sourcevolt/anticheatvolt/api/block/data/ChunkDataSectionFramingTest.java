package com.sourcevolt.anticheatvolt.api.block.data;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;

import io.netty.handler.codec.DecoderException;

class ChunkDataSectionFramingTest {

    @Test
    void readsLengthPrefixedSectionPayloadAndLeavesBlockEntityCountUntouched() {
        PacketSerializer writer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        writer.writeVarInt(3);
        writer.writeByte(0x11);
        writer.writeByte(0x22);
        writer.writeByte(0x33);
        writer.writeVarInt(0); // following block-entity count

        byte[] bytes = new byte[writer.readableBytes()];
        writer.getBytes(0, bytes);
        writer.release();

        PacketSerializer packet = new PacketSerializer(null, bytes);
        PacketSerializer sections = ChunkData.readSectionData(packet);
        try {
            byte[] payload = new byte[3];
            sections.readBytes(payload);
            assertArrayEquals(new byte[] {0x11, 0x22, 0x33}, payload);
            assertEquals(0, sections.readableBytes());
            assertEquals(0, packet.readVarInt());
            assertEquals(0, packet.readableBytes());
        } finally {
            sections.release();
            packet.release();
        }
    }

    @Test
    void rejectsSectionPayloadLengthLargerThanRemainingPacket() {
        PacketSerializer packet = new PacketSerializer(null, new byte[] {5, 1, 2});
        try {
            assertThrows(DecoderException.class, () -> ChunkData.readSectionData(packet));
        } finally {
            packet.release();
        }
    }

    @Test
    void rejectsNegativeSectionPayloadLength() {
        PacketSerializer writer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        writer.writeVarInt(-1);
        byte[] bytes = new byte[writer.readableBytes()];
        writer.getBytes(0, bytes);
        writer.release();

        PacketSerializer packet = new PacketSerializer(null, bytes);
        try {
            assertThrows(DecoderException.class, () -> ChunkData.readSectionData(packet));
        } finally {
            packet.release();
        }
    }
}
