package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.json.parser.ParseException;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutBlockChange;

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
        assertTrue(version.hasMaterialStateId(10));
        assertTrue(version.hasMaterialStateId(13));
        assertTrue(!version.hasMaterialStateId(14));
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
        NPacketPlayOutBlockChange packet = new NPacketPlayOutBlockChange();
        packet.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(12, 64, -7);
        packet.resolveModernBlockState(0, version);

        assertNotNull(packet.type, "The supplied protocol table must resolve the state ID");
        assertEquals(12, packet.pos.getX());
        assertEquals(64, packet.pos.getY());
        assertEquals(-7, packet.pos.getZ());
        assertEquals(0L, packet.stateId);
        assertEquals("air", packet.type.getId());
    }

    @Test
    void unknownModernStateIdDoesNotSilentlyBecomeAir() {
        TestNamedVersion version = new TestNamedVersion();
        try {
            version.load("[{\"name\":\"air\",\"diggable\":false,\"transparent\":true,\"minStateId\":0,\"maxStateId\":0}]");
        } catch (ParseException exception) {
            throw new AssertionError(exception);
        }
        NPacketPlayOutBlockChange packet = new NPacketPlayOutBlockChange();
        packet.resolveModernBlockState(99, version);

        assertEquals(99L, packet.stateId);
        assertNull(packet.type);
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
