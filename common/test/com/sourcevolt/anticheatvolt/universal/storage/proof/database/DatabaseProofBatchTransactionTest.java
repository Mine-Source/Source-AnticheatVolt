package com.sourcevolt.anticheatvolt.universal.storage.proof.database;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.universal.Proof;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

class DatabaseProofBatchTransactionTest {

    @Test
    void commitsTheWholeBatchAndRestoresAutoCommit() throws Exception {
        AtomicInteger commits = new AtomicInteger();
        AtomicInteger rollbacks = new AtomicInteger();
        AtomicReference<Boolean> autoCommit = new AtomicReference<>(true);
        Connection connection = connection(commits, rollbacks, autoCommit, false);

        DatabaseNegativityProofStorage.persistProofBatch(connection, proofs());

        assertEquals(1, commits.get());
        assertEquals(0, rollbacks.get());
        assertTrue(autoCommit.get());
    }

    @Test
    void rollsBackEveryInsertWhenAnyProofFails() {
        AtomicInteger commits = new AtomicInteger();
        AtomicInteger rollbacks = new AtomicInteger();
        AtomicReference<Boolean> autoCommit = new AtomicReference<>(true);
        Connection connection = connection(commits, rollbacks, autoCommit, true);

        assertThrows(SQLException.class,
                () -> DatabaseNegativityProofStorage.persistProofBatch(connection, proofs()));

        assertEquals(0, commits.get());
        assertEquals(1, rollbacks.get());
        assertTrue(autoCommit.get());
    }

    private static Connection connection(AtomicInteger commits, AtomicInteger rollbacks,
            AtomicReference<Boolean> autoCommit, boolean failSecondInsert) {
        AtomicInteger inserts = new AtomicInteger();
        PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(), new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("executeUpdate")) {
                        int insert = inserts.incrementAndGet();
                        if (failSecondInsert && insert == 2) throw new SQLException("simulated insert failure");
                        return 1;
                    }
                    return defaultValue(method.getReturnType());
                });
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getAutoCommit": return autoCommit.get();
                        case "setAutoCommit": autoCommit.set((Boolean) args[0]); return null;
                        case "prepareStatement": return statement;
                        case "commit": commits.incrementAndGet(); return null;
                        case "rollback": rollbacks.incrementAndGet(); return null;
                        default: return defaultValue(method.getReturnType());
                    }
                });
    }

    private static List<Proof> proofs() {
        List<Proof> proofs = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            proofs.add(new Proof(i, UUID.randomUUID(), ReportType.INFO, CheatKeys.SPEED,
                    "SpeedA", 40, 1L, 80, new Timestamp(1_000L + i),
                    "delta=0.2", Version.V1_21_11, 1L, new double[]{20.0D}));
        }
        return proofs;
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0.0F;
        if (type == double.class) return 0.0D;
        return null;
    }
}
