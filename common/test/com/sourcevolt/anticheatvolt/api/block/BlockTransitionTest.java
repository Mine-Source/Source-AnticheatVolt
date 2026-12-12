package com.sourcevolt.anticheatvolt.api.block;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.item.CompensatedMaterial;

class BlockTransitionTest {

    @Test
    void expiryEndIsExclusive() {
        BlockTransition transition = new BlockTransition(100, 200,
                new CompensatedMaterial("stone"), new CompensatedMaterial("dirt"), 1, 2, 3);

        assertFalse(transition.expiredAt(199));
        assertTrue(transition.expiredAt(200));
        assertTrue(transition.expiredAt(201));
    }
}
