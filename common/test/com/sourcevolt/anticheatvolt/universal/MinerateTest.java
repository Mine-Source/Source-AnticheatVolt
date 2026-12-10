package com.sourcevolt.anticheatvolt.universal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.HashMap;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.universal.Minerate.MinerateType;

class MinerateTest {

    @Test
    void fillsMissingTypesInItsDefensiveCopy() {
        HashMap<MinerateType, Integer> input = new HashMap<>();
        input.put(MinerateType.DIAMOND, 3);

        Minerate minerate = new Minerate(input, 3);

        assertEquals(3, minerate.getMinerateType(MinerateType.DIAMOND));
        for (MinerateType type : MinerateType.values()) {
            assertNotNull(minerate.getMinerateType(type), "Missing default for " + type);
        }
        assertEquals(1, minerate.getMined().size() >= MinerateType.values().length ? 1 : 0);
        assertEquals(1 + MinerateType.values().length - 1, minerate.getInventoryLoreString().length);
        assertEquals(1, input.size(), "Constructor must not mutate the caller's map");
    }
}
