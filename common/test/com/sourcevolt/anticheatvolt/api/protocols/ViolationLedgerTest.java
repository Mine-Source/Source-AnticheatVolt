package com.sourcevolt.anticheatvolt.api.protocols;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ViolationLedgerTest {

    @Test
    void accumulatesConfidenceWeightedViolationAndDecaysIt() {
        ViolationLedger ledger = new ViolationLedger(1_000_000L);
        ViolationLedger.Snapshot first = ledger.record("speed", 80, 5, "delta=0.8", 1_000_000L);
        assertEquals(4.0D, first.violationLevel, 0.0001D);
        ViolationLedger.Snapshot second = ledger.record("speed", 50, 2, "delta=0.7", 2_000_000L);
        assertEquals(3.0D, second.violationLevel, 0.0001D);
        assertEquals(2, second.evidence.size());
        assertEquals(50, second.confidence);
        assertEquals(1.5D, ledger.get("speed", 3_000_000L).violationLevel, 0.0001D);
    }

    @Test
    void rejectsInvalidEvidenceAndIgnoresOutOfOrderSamples() {
        ViolationLedger ledger = new ViolationLedger(1_000_000L);
        ledger.record("flight", 90, 4, "proof", 10L);
        ViolationLedger.Snapshot unchanged = ledger.record("flight", 100, 10, "late", 9L);
        assertEquals(3.6D, unchanged.violationLevel, 0.0001D);
        assertEquals(1, unchanged.evidence.size());
        assertEquals(10L, unchanged.lastTimestampNanos);
        assertThrows(IllegalArgumentException.class, () -> ledger.record("flight", 101, 1, "x", 11L));
        assertThrows(IllegalArgumentException.class, () -> ledger.record(" ", 50, 1, "x", 11L));
    }

    @Test
    void boundsEvidenceAndCheckCount() {
        ViolationLedger ledger = new ViolationLedger(1_000_000L);
        for (int i = 0; i < 30; i++) ledger.record("check", 100, 1, "e" + i, i);
        assertEquals(16, ledger.get("check", 30).evidence.size());
        for (int i = 0; i < 140; i++) ledger.record("check-" + i, 100, 1, "proof", 100 + i);
        assertEquals(ViolationLedger.MAX_CHECKS, ledger.checkCount());
        assertTrue(ledger.snapshot(300).size() <= ViolationLedger.MAX_CHECKS);
    }

    @Test
    void rejectsOverlongCheckNamesInsteadOfMergingDistinctChecks() {
        ViolationLedger ledger = new ViolationLedger(1_000_000L);
        String prefix = "x".repeat(96);
        assertThrows(IllegalArgumentException.class,
                () -> ledger.record(prefix + "-first", 100, 1, "first", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ledger.record(prefix + "-second", 100, 1, "second", 2L));
        assertThrows(IllegalArgumentException.class, () -> ledger.get(prefix + "-first", 3L));
        assertEquals(0, ledger.checkCount());
    }

    @Test
    void truncatesProofAndClearsSessionState() {
        ViolationLedger ledger = new ViolationLedger(1_000_000L);
        String proof = "x".repeat(1_000);
        ViolationLedger.Snapshot result = ledger.record("combat", 75, 3, proof, 1L);
        assertEquals(512, result.evidence.get(0).proof.length());
        ledger.clear();
        assertEquals(0, ledger.checkCount());
        assertEquals(0.0D, ledger.get("combat", 2L).violationLevel);
    }
}
