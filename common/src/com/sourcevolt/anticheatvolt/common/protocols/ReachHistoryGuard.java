package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;

/** Conservative validation for time-aligned Reach geometry inputs. */
final class ReachHistoryGuard {
    private ReachHistoryGuard() {}

    static boolean hasHistoricalPair(MovementHistory.Frame movement,
            WorldReplicationHistory.EntityChange target, String world) {
        return movement != null && target != null && !target.removed
                && world != null && world.equals(movement.world) && world.equals(target.world);
    }
}
