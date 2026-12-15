package com.sourcevolt.anticheatvolt.universal;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Timestamp;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

class ProofTest {

    @Test
    void defensivelyCopiesMutableTimestampAndTpsArray() {
        Timestamp originalTime = new Timestamp(123_456L);
        double[] originalTps = {20.0D, 19.95D};
        Proof proof = new Proof(1, UUID.randomUUID(), ReportType.INFO, CheatKeys.SPEED,
                "SpeedA", 42, 3L, 85, originalTime, "delta=0.31",
                Version.V1_21_11, 7L, originalTps);

        originalTime.setTime(999_999L);
        originalTps[0] = 0.0D;
        assertEquals(123_456L, proof.getTime().getTime());
        assertEquals(20.0D, proof.getTps()[0], 0.0D);

        Timestamp returnedTime = proof.getTime();
        returnedTime.setTime(1L);
        double[] returnedTps = proof.getTps();
        returnedTps[1] = 0.0D;
        assertEquals(123_456L, proof.getTime().getTime());
        assertEquals(19.95D, proof.getTps()[1], 0.0D);
    }

    @Test
    void rejectsMissingIdentityFieldsAndNormalizesNullTps() {
        assertThrows(NullPointerException.class, () -> new Proof(1, null, ReportType.INFO,
                CheatKeys.SPEED, "SpeedA", 0, 1L, 50, null, "", Version.V1_21_11, 0L, null));
        Proof proof = new Proof(1, UUID.randomUUID(), ReportType.INFO, CheatKeys.SPEED,
                null, 0, 1L, 50, null, "", Version.V1_21_11, 0L, null);
        assertNotNull(proof.getTps());
        assertEquals(0, proof.getTps().length);
        assertNull(proof.getTime());
    }
}
