package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScaffoldRiseAnalyzerTest {

    private BlockPlacementHistory.Frame underfoot(long time, double y, boolean onGround) {
        int blockY = (int) Math.floor(y) - 1;
        return new BlockPlacementHistory.Frame(time, "world", "STONE",
                0, blockY, 0, 0.5D, y, 0.5D, 0, 80, onGround);
    }

    @Test
    void flagsOnlyRepeatedRapidVerticalUnderfootPlacements() {
        ScaffoldRiseAnalyzer analyzer = new ScaffoldRiseAnalyzer();
        for (int i = 0; i < 4; i++) {
            assertNull(analyzer.accept(underfoot(i * 300_000_000L, 65.1D + i, false)));
        }
        ScaffoldRiseAnalyzer.Finding finding =
                analyzer.accept(underfoot(1_200_000_000L, 69.1D, false));
        assertNotNull(finding);
        assertEquals(4, finding.consecutiveRises);
        assertEquals(70, finding.confidence());
        assertEquals(1L, finding.severity());
    }

    @Test
    void ignoresNormalBridgingAndGroundedPlacements() {
        ScaffoldRiseAnalyzer analyzer = new ScaffoldRiseAnalyzer();
        for (int i = 0; i < 12; i++) {
            double x = i + 0.5D;
            BlockPlacementHistory.Frame bridge = new BlockPlacementHistory.Frame(
                    i * 100_000_000L, "world", "STONE", i, 64, 0,
                    x, 65.0D, 0.5D, 0, 0, true);
            assertNull(analyzer.accept(bridge));
        }
        assertEquals(0, analyzer.getConsecutiveRises());
    }

    @Test
    void ignoresSingleJumpAndResetsAfterLongGaps() {
        ScaffoldRiseAnalyzer analyzer = new ScaffoldRiseAnalyzer();
        assertNull(analyzer.accept(underfoot(0L, 65.1D, false)));
        assertNull(analyzer.accept(underfoot(300_000_000L, 66.1D, false)));
        assertNull(analyzer.accept(underfoot(2_000_000_000L, 67.1D, false)));
        assertNull(analyzer.accept(underfoot(2_300_000_000L, 68.1D, false)));
        assertEquals(1, analyzer.getConsecutiveRises());
    }

    @Test
    void resetsAcrossWorldsAndRejectsNonFiniteCoordinates() {
        ScaffoldRiseAnalyzer analyzer = new ScaffoldRiseAnalyzer();
        analyzer.accept(underfoot(0L, 65.1D, false));
        BlockPlacementHistory.Frame otherWorld = new BlockPlacementHistory.Frame(
                100_000_000L, "world-nether", "STONE", 0, 65, 0,
                0.5D, 66.1D, 0.5D, 0, 0, false);
        assertNull(analyzer.accept(otherWorld));
        assertThrows(IllegalArgumentException.class, () ->
                new BlockPlacementHistory.Frame(1, "world", "STONE", 0, 64, 0,
                        Double.POSITIVE_INFINITY, 65, 0, 0, 0, false));
    }
}
