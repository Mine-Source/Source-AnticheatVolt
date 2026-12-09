package com.sourcevolt.anticheatvolt.api.packets;

import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockPlace;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;

/**
 * Packet-only validation safe to execute on a Netty event loop.
 *
 * <p>This class must remain independent of Bukkit, player state, worlds and
 * scheduler APIs. It rejects only malformed protocol values; gameplay checks
 * belong on the entity scheduler. Unknown packet types are allowed through.</p>
 */
public final class PacketPreflightPolicy {

    /**
     * Minecraft's horizontal world border is approximately 29.999984 blocks
     * from the origin. A small margin accommodates protocol implementations.
     */
    public static final double MAX_ABSOLUTE_COORDINATE = 32_000_000.0D;

    private PacketPreflightPolicy() {
    }

    /**
     * Returns false for malformed movement, block-use or held-slot values.
     * This policy deliberately avoids contextual/world-dependent decisions.
     */
    public static boolean isAllowed(NPacket packet) {
        if (packet instanceof NPacketPlayInFlying) {
            return isValidMovement((NPacketPlayInFlying) packet);
        }
        if (packet instanceof NPacketPlayInBlockPlace) {
            return isValidBlockPlace((NPacketPlayInBlockPlace) packet);
        }
        if (packet instanceof NPacketPlayInHeldItemSlot) {
            int slot = ((NPacketPlayInHeldItemSlot) packet).slot;
            return slot >= 0 && slot <= 8;
        }
        return true;
    }

    private static boolean isValidMovement(NPacketPlayInFlying movement) {
        if (movement.hasPos && (!isCoordinate(movement.x)
                || !isCoordinate(movement.y)
                || !isCoordinate(movement.z))) {
            return false;
        }
        return !movement.hasLook
                || (Float.isFinite(movement.yaw) && Float.isFinite(movement.pitch));
    }

    private static boolean isValidBlockPlace(NPacketPlayInBlockPlace packet) {
        if (packet.hand == null) {
            return false;
        }
        if (packet.pos == null) {
            // 1.21+ carries player rotation instead of a block hit vector.
            return Float.isFinite(packet.yaw) && Float.isFinite(packet.pitch);
        }
        // Older protocols carry a normalized hit vector within the block.
        return isNormalizedHitCoordinate(packet.cursorX)
                && isNormalizedHitCoordinate(packet.cursorY)
                && isNormalizedHitCoordinate(packet.cursorZ);
    }

    private static boolean isNormalizedHitCoordinate(float value) {
        return Float.isFinite(value) && value >= 0.0F && value <= 1.0F;
    }

    private static boolean isCoordinate(double value) {
        return Double.isFinite(value) && Math.abs(value) <= MAX_ABSOLUTE_COORDINATE;
    }
}
