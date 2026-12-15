package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PingSpoofSampleWindowTest {
    @Test
    void countsOnlySamplesInsideTheConfiguredWindow() {
        PingSpoofSampleWindow window = new PingSpoofSampleWindow(1_000L);
        assertEquals(1, window.record(10_000L));
        assertEquals(2, window.record(10_500L));
        assertEquals(3, window.record(11_500L));
        assertEquals(1, window.record(12_501L));
    }

    @Test
    void resetsOnOutOfOrderTimeAndExplicitReset() {
        PingSpoofSampleWindow window = new PingSpoofSampleWindow(1_000L);
        assertEquals(1, window.record(20_000L));
        assertEquals(1, window.record(19_999L));
        window.reset();
        assertEquals(0, window.count());
        assertEquals(1, window.record(20_001L));
    }

    @Test
    void rejectsNonPositiveWindow() {
        assertThrows(IllegalArgumentException.class, () -> new PingSpoofSampleWindow(0L));
    }
}
