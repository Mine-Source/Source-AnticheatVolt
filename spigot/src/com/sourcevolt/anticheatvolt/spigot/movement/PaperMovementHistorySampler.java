package com.sourcevolt.anticheatvolt.spigot.movement;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;

/**
 * Adds low-frequency server-authoritative heartbeat frames when a player has
 * not produced a movement event recently. This keeps rewind checks usable for
 * stationary attackers without polling or mutating player state asynchronously.
 */
public final class PaperMovementHistorySampler {
    private static final long MIN_SAMPLE_INTERVAL_NANOS = 200_000_000L;

    private PaperMovementHistorySampler() {
    }

    /** Must be invoked by Paper on the primary server thread. */
    public static void sampleOnlinePlayers() {
        long now = System.nanoTime();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player == null || player.hasMetadata("NPC") || !player.isOnline()) {
                continue;
            }

            NegativityPlayer state = NegativityPlayer.getCached(player.getUniqueId());
            if (state == null || state.isDisconnecting()) {
                continue;
            }

            MovementHistory.Frame previous = state.movementHistory.latest();
            if (previous != null && now - previous.timestampNanos < MIN_SAMPLE_INTERVAL_NANOS) {
                continue;
            }

            Location location = player.getLocation();
            if (location.getWorld() == null) {
                continue;
            }

            boolean sameWorld = previous != null
                    && location.getWorld().getName().equals(previous.world);
            double deltaX = sameWorld ? location.getX() - previous.x : 0.0D;
            double deltaY = sameWorld ? location.getY() - previous.y : 0.0D;
            double deltaZ = sameWorld ? location.getZ() - previous.z : 0.0D;

            state.movementHistory.add(new MovementHistory.Frame(
                    Math.max(0L, state.getTicks()),
                    now,
                    location.getWorld().getName(),
                    location.getX(), location.getY(), location.getZ(),
                    deltaX, deltaY, deltaZ,
                    location.getYaw(), location.getPitch(),
                    player.isOnGround(), false, player.getEyeHeight()));
        }
    }
}
