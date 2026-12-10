package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

import java.util.List;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.movement.BlockPlacementHistory;
import com.sourcevolt.anticheatvolt.api.movement.ScaffoldRiseAnalyzer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckProcessor;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatHover;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

/**
 * Conservative scaffold-rise sequence check based on placements actually
 * accepted by Paper, rather than inferring placements from legacy packet fields.
 * It emits moderator evidence only; staged punishment policy is separate.
 */
public final class ScaffoldRiseCheckProcessor implements CheckProcessor {
    private static final long ALERT_COOLDOWN_NANOS = 2_000_000_000L;

    private final Cheat cheat = Cheat.forKey(CheatKeys.SCAFFOLD);
    private final NegativityPlayer playerState;
    private final ScaffoldRiseAnalyzer analyzer = new ScaffoldRiseAnalyzer();
    private long lastProcessedTimestamp = Long.MIN_VALUE;
    private long lastAlertTimestamp = Long.MIN_VALUE;

    public ScaffoldRiseCheckProcessor(NegativityPlayer playerState) {
        this.playerState = playerState;
    }

    @Override
    public void handlePacketReceived(com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent event) {
        Player player = event.getPlayer();
        if (!playerState.hasDetectionActive(cheat) || !cheat.checkActive("rise-slot")) return;
        evaluateRecentPlacements(player);
    }

    private void evaluateRecentPlacements(Player player) {
        List<BlockPlacementHistory.Frame> frames = playerState.blockPlacementHistory.snapshot();
        String world = player.getWorld().getName();
        for (BlockPlacementHistory.Frame frame : frames) {
            if (frame.timestampNanos <= lastProcessedTimestamp) continue;
            lastProcessedTimestamp = frame.timestampNanos;
            if (!frame.world.equals(world)) {
                analyzer.reset();
                continue;
            }
            ScaffoldRiseAnalyzer.Finding finding = analyzer.accept(frame);
            if (finding == null) continue;
            if (lastAlertTimestamp != Long.MIN_VALUE
                    && frame.timestampNanos - lastAlertTimestamp < ALERT_COOLDOWN_NANOS) continue;
            report(player, finding);
            lastAlertTimestamp = frame.timestampNanos;
        }
    }

    private void report(Player player, ScaffoldRiseAnalyzer.Finding finding) {
        BlockPlacementHistory.Frame frame = finding.lastPlacement;
        String proof = String.format(Locale.ROOT,
                "Repeated Paper-confirmed underfoot placements: rises=%d, lastDy=%.3f, horizontalDrift=%.3f, block=%s@%d,%d,%d",
                finding.consecutiveRises, finding.lastVerticalRise, finding.horizontalDrift,
                frame.material, frame.blockX, frame.blockY, frame.blockZ);
        Negativity.alertMod(ReportType.WARNING, player, cheat, finding.confidence(),
                "rise-sequence", proof,
                new CheatHover.Literal("Consecutive upward placements: " + finding.consecutiveRises),
                finding.severity());
    }

    @Override
    public void stop() {
        lastProcessedTimestamp = Long.MIN_VALUE;
        lastAlertTimestamp = Long.MIN_VALUE;
        analyzer.reset();
    }
}
