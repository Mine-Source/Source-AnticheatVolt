package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

import java.util.List;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.movement.BlockPlacementHistory;
import com.sourcevolt.anticheatvolt.api.protocols.CheckProcessor;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatHover;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

/**
 * Conservative scaffold-rise sequence check based on placements actually
 * accepted by Paper, rather than inferring placements from legacy packet fields.
 *
 * <p>It deliberately emits moderator evidence only. Automatic sanctions are
 * controlled by the staged punishment gate and remain disabled by default.</p>
 */
public final class ScaffoldRiseCheckProcessor implements CheckProcessor {
    private static final int REQUIRED_CONSECUTIVE_RISES = 4;
    private static final long MAX_SEQUENCE_NANOS = 2_000_000_000L;
    private static final long MAX_GAP_NANOS = 750_000_000L;
    private static final long ALERT_COOLDOWN_NANOS = 2_000_000_000L;
    private static final double MIN_VERTICAL_RISE = 0.35D;
    private static final double MAX_VERTICAL_RISE = 1.30D;
    private static final double MAX_HORIZONTAL_DRIFT = 0.30D;

    private final Cheat cheat = Cheat.forKey(CheatKeys.SCAFFOLD);
    private final NegativityPlayer playerState;
    private long lastProcessedTimestamp = Long.MIN_VALUE;
    private long firstRiseTimestamp;
    private long lastAlertTimestamp = Long.MIN_VALUE;
    private int consecutiveRises;
    private BlockPlacementHistory.Frame previousPlacement;

    public ScaffoldRiseCheckProcessor(NegativityPlayer playerState) {
        this.playerState = playerState;
    }

    @Override
    public void handlePacketReceived(com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent event) {
        Player player = event.getPlayer();
        if (!playerState.hasDetectionActive(cheat) || !cheat.checkActive("rise-slot")) {
            return;
        }
        evaluateRecentPlacements(player);
    }

    private void evaluateRecentPlacements(Player player) {
        List<BlockPlacementHistory.Frame> frames = playerState.blockPlacementHistory.snapshot();
        for (BlockPlacementHistory.Frame frame : frames) {
            if (frame.timestampNanos <= lastProcessedTimestamp) continue;
            lastProcessedTimestamp = frame.timestampNanos;

            if (!frame.world.equals(player.getWorld().getName()) || !isDirectlyUnderFoot(frame)) {
                resetSequence();
                previousPlacement = frame;
                continue;
            }

            if (previousPlacement == null || !previousPlacement.world.equals(frame.world)) {
                startSequence(frame);
                continue;
            }

            long gap = frame.timestampNanos - previousPlacement.timestampNanos;
            double verticalRise = frame.playerY - previousPlacement.playerY;
            double dx = frame.playerX - previousPlacement.playerX;
            double dz = frame.playerZ - previousPlacement.playerZ;
            double horizontalDrift = Math.sqrt(dx * dx + dz * dz);

            if (gap > 0L && gap <= MAX_GAP_NANOS
                    && verticalRise >= MIN_VERTICAL_RISE && verticalRise <= MAX_VERTICAL_RISE
                    && horizontalDrift <= MAX_HORIZONTAL_DRIFT) {
                if (consecutiveRises == 0) firstRiseTimestamp = previousPlacement.timestampNanos;
                consecutiveRises++;
            } else {
                consecutiveRises = 0;
                firstRiseTimestamp = 0L;
            }
            previousPlacement = frame;

            if (consecutiveRises >= REQUIRED_CONSECUTIVE_RISES
                    && frame.timestampNanos - firstRiseTimestamp <= MAX_SEQUENCE_NANOS
                    && (lastAlertTimestamp == Long.MIN_VALUE
                    || frame.timestampNanos - lastAlertTimestamp >= ALERT_COOLDOWN_NANOS)) {
                reportSequence(player, frame, verticalRise, horizontalDrift);
                lastAlertTimestamp = frame.timestampNanos;
                resetSequence();
                previousPlacement = frame;
            }
        }
    }

    private boolean isDirectlyUnderFoot(BlockPlacementHistory.Frame frame) {
        if (frame.onGround) return false;
        int playerBlockX = floor(frame.playerX);
        int playerBlockY = floor(frame.playerY);
        int playerBlockZ = floor(frame.playerZ);
        return frame.blockX == playerBlockX
                && frame.blockZ == playerBlockZ
                && frame.blockY == playerBlockY - 1;
    }

    private void startSequence(BlockPlacementHistory.Frame frame) {
        consecutiveRises = 0;
        firstRiseTimestamp = 0L;
        previousPlacement = frame;
    }

    private void resetSequence() {
        consecutiveRises = 0;
        firstRiseTimestamp = 0L;
    }

    private void reportSequence(Player player, BlockPlacementHistory.Frame frame,
            double verticalRise, double horizontalDrift) {
        int confidence = Math.min(95, 70 + Math.max(0, consecutiveRises - REQUIRED_CONSECUTIVE_RISES) * 5);
        String proof = String.format(Locale.ROOT,
                "Repeated Paper-confirmed underfoot placements: rises=%d, lastDy=%.3f, horizontalDrift=%.3f, block=%s@%d,%d,%d",
                consecutiveRises, verticalRise, horizontalDrift, frame.material,
                frame.blockX, frame.blockY, frame.blockZ);
        Negativity.alertMod(ReportType.WARNING, player, cheat, confidence,
                "rise-sequence", proof,
                new CheatHover.Literal("Consecutive upward placements: " + consecutiveRises),
                Math.max(1, consecutiveRises - REQUIRED_CONSECUTIVE_RISES + 1));
    }

    private static int floor(double coordinate) {
        if (!Double.isFinite(coordinate) || coordinate < Integer.MIN_VALUE || coordinate > Integer.MAX_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) Math.floor(coordinate);
    }

    @Override
    public void stop() {
        lastProcessedTimestamp = Long.MIN_VALUE;
        firstRiseTimestamp = 0L;
        lastAlertTimestamp = Long.MIN_VALUE;
        consecutiveRises = 0;
        previousPlacement = null;
    }
}
