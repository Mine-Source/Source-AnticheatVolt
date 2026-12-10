package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.json.parser.ParseException;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutBlockChange;
import com.sourcevolt.anticheatvolt.universal.Version;

class NamedVersionBlockStateTest {

    @Test
    void loadsEveryBlockStateIdIntoTheModernProtocolMaterialTable() throws ParseException {
        TestNamedVersion version = new TestNamedVersion();
        version.load("["
                + "{\"name\":\"air\",\"diggable\":false,\"transparent\":true,\"minStateId\":0,\"maxStateId\":0},"
                + "{\"name\":\"oak_stairs\",\"diggable\":true,\"transparent\":false,\"minStateId\":10,\"maxStateId\":13}"
                + "]");

        Material first = version.material(10);
        Material last = version.material(13);
        assertEquals("oak_stairs", first.getId());
        assertEquals("oak_stairs", last.getId());
        assertTrue(first.isSolid());
        assertTrue(!first.isTransparent());
        assertEquals("air", version.material(0).getId());
    }

    @Test
    void modernSingleBlockChangeConsumesAndResolvesItsStateId() {
        TestNamedVersion version = new TestNamedVersion();
        try {
            version.load("[{\"name\":\"air\",\"diggable\":false,\"transparent\":true,\"minStateId\":0,\"maxStateId\":0}]");
        } catch (ParseException exception) {
            throw new AssertionError(exception);
        }
        PacketSerializer serializer = new PacketSerializer((com.sourcevolt.anticheatvolt.api.entity.Player) null);
        serializer.writeLong(packPosition(12, 64, -7));
        serializer.writeVarInt(0);

        NPacketPlayOutBlockChange packet = new NPacketPlayOutBlockChange();
        packet.read(serializer, Version.V1_21_11);

        assertNotNull(packet.type, "The real 1.21.11 protocol table must be loaded");
        assertEquals(12, packet.pos.getX());
        assertEquals(64, packet.pos.getY());
        assertEquals(-7, packet.pos.getZ());
        assertEquals(0L, packet.stateId);
        assertEquals("air", packet.type.getId());
        assertEquals(0, serializer.readableBytes());
    }

    private static long packPosition(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38
                | ((long) z & 0x3FFFFFFL) << 12
                | ((long) y & 0xFFFL);
    }

    private static final class TestNamedVersion extends NamedVersion {
        private TestNamedVersion() {
            super("test");
        }

        private void load(String json) throws ParseException {
            loadBlocks(json);
        }

        private Material material(int stateId) {
            return materials.get(stateId);
        }
    }
}
