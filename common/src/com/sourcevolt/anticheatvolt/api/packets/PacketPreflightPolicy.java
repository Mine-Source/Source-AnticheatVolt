package com.sourcevolt.anticheatvolt.api.packets;

import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;

/**
 * Packet-only validation safe to execute on a Netty event loop.
 *
 * <p>This class must remain independent of Bukkit, player state, worlds and
 * scheduler APIs. It intentionally rejects only structurally impossible
 * movement values; gameplay checks belong on the entity scheduler.</p>
 */
public final class PacketPreflightPolicy {

    /**
     * Minecraft's horizontal world border is approximately 29.999984 blocks
     * from the origin. Keep a small protocol-safe margin for implementations
     * that use the full signed coordinate range.
     */
    public static final double MAX_ABSOLUTE_COORDINATE = 32_000_000.0D;

    private PacketPreflightPolicy() {
    }

    /**
     * Returns false only for movement packets containing non-finite values or
     * coordinates outside the supported world-coordinate envelope.
     * Unknown packet types are deliberately allowed through.
     */
    public static boolean isAllowed(NPacket packet) {
        if (!(packet instanceof NPacketPlayInFlying)) {
            return true;
        }

        NPacketPlayInFlying movement = (NPacketPlayInFlying) packet;
        if (movement.hasPos && (!isCoordinate(movement.x)
                || !isCoordinate(movement.y)
                || !isCoordinate(movement.z))) {
            return false;
        }

        return !movement.hasLook
                || (Float.isFinite(movement.yaw) && Float.isFinite(movement.pitch));
    }

    private static boolean isCoordinate(double value) {
        return Double.isFinite(value) && Math.abs(value) <= MAX_ABSOLUTE_COORDINATE;
    }
}
