package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

class NPacketPlayInPlayerInputTest {

    @Test
    void decodesAllMinecraft12111PlayerInputFlags() {
        int flags = (1 << 0) | (1 << 3) | (1 << 4) | (1 << 6);
        PacketSerializer serializer = new PacketSerializer(null, new byte[] {(byte) flags});
        try {
            NPacketPlayInPlayerInput packet = new NPacketPlayInPlayerInput();
            packet.read(serializer, Version.V1_21_11);
            assertEquals(1.0F, packet.forward);
            assertEquals(-1.0F, packet.sideways);
            assertTrue(packet.jumping);
            assertFalse(packet.sneaking);
            assertTrue(packet.sprinting);
            assertEquals(PacketType.Client.PLAYER_INPUT, packet.getPacketType());
        } finally {
            serializer.release();
        }
    }

    @Test
    void mapsPlayerInputAtTheCorrect12111PacketId() {
        Version version = Version.V1_21_11;
        int packetId = version.getNamedVersion().getPacketId(PacketType.Client.PLAYER_INPUT);
        assertTrue(packetId >= 0);
        assertEquals(PacketType.Client.PLAYER_INPUT,
                version.getNamedVersion().getPacketType(PacketDirection.CLIENT_TO_SERVER, packetId));
    }
}
