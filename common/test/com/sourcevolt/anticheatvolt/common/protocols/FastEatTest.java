package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class FastEatTest {

    @Test
    void missingConsumedItemDoesNotCreateRollbackMaterial() {
        assertNull(FastEat.getConsumedMaterial(null));
    }
}
