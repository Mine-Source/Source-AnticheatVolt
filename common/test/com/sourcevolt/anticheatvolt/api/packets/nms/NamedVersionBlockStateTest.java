package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void usesCollisionMetadataRatherThanDiggabilityForSolidity() throws ParseException {
        TestNamedVersion version = new TestNamedVersion();
        version.load("["
                + "{\"name\":\"water\",\"diggable\":true,\"transparent\":true,"
                + "\"boundingBox\":\"empty\",\"minStateId\":0,\"maxStateId\":0},"
                + "{\"name\":\"bedrock\",\"diggable\":false,\"transparent\":false,"
                + "\"boundingBox\":\"block\",\"minStateId\":1,\"maxStateId\":1}]");

        assertFalse(version.material(0).isSolid());
        assertTrue(version.material(1).isSolid());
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

    @Test
    void reconstructsEnumAndBooleanBlockPropertiesFromProtocolStateIds() throws ParseException {
        TestNamedVersion version = new TestNamedVersion();
        version.load("["
                + "{\"name\":\"oak_log\",\"diggable\":true,\"transparent\":false,"
                + "\"minStateId\":130,\"maxStateId\":132,\"states\":["
                + "{\"name\":\"axis\",\"type\":\"enum\",\"num_values\":3,\"values\":[\"x\",\"y\",\"z\"]}]},"
                + "{\"name\":\"oak_stairs\",\"diggable\":true,\"transparent\":false,"
                + "\"minStateId\":2874,\"maxStateId\":2953,\"states\":["
                + "{\"name\":\"facing\",\"type\":\"enum\",\"num_values\":4,\"values\":[\"north\",\"south\",\"west\",\"east\"]},"
                + "{\"name\":\"half\",\"type\":\"enum\",\"num_values\":2,\"values\":[\"top\",\"bottom\"]},"
                + "{\"name\":\"shape\",\"type\":\"enum\",\"num_values\":5,\"values\":[\"straight\",\"inner_left\",\"inner_right\",\"outer_left\",\"outer_right\"]},"
                + "{\"name\":\"waterlogged\",\"type\":\"bool\",\"num_values\":2}]}]");

        assertEquals("minecraft:oak_log[axis=x]", version.getBlockData(130));
        assertEquals("minecraft:oak_log[axis=y]", version.getBlockData(131));
        assertEquals("minecraft:oak_log[axis=z]", version.getBlockData(132));
        assertEquals("minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]",
                version.getBlockData(2885));
        assertNull(version.getBlockData(4000));
    }

    @Test
    void resolvesPacketIdsFromTheMapContainingTheRequestedPacketType() {
        TestNamedVersion version = new TestNamedVersion();
        version.registerClientPacket(23, com.sourcevolt.anticheatvolt.api.packets.PacketType.Client.POSITION);

        assertEquals(23, version.getPacketId(com.sourcevolt.anticheatvolt.api.packets.PacketType.Client.POSITION));
    }

    private static final class TestNamedVersion extends NamedVersion {
        private TestNamedVersion() {
            super("test");
        }

        private void load(String json) throws ParseException {
            loadBlocks(json);
        }

        private void registerClientPacket(int packetId, com.sourcevolt.anticheatvolt.api.packets.PacketType.Client type) {
            playIn.put(packetId, type);
        }

        private Material material(int stateId) {
            return materials.get(stateId);
        }
    }
}
