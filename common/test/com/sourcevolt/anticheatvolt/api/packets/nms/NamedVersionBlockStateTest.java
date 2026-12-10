package com.sourcevolt.anticheatvolt.api.packets.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.json.parser.ParseException;
import com.sourcevolt.anticheatvolt.api.item.Material;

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
