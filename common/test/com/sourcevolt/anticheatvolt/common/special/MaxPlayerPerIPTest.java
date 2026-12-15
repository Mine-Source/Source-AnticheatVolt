package com.sourcevolt.anticheatvolt.common.special;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MaxPlayerPerIPTest {

    @Test
    void allowsConnectionsBelowTheConfiguredPerIpLimit() {
        assertFalse(MaxPlayerPerIP.shouldKick(0, 4));
        assertFalse(MaxPlayerPerIP.shouldKick(3, 4));
    }

    @Test
    void rejectsTheNextConnectionAtTheConfiguredPerIpLimit() {
        assertTrue(MaxPlayerPerIP.shouldKick(4, 4));
        assertTrue(MaxPlayerPerIP.shouldKick(5, 4));
    }
}
