package com.sourcevolt.anticheatvolt.api.packets;

import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockPlace;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity;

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
     * Returns false for malformed movement, block-use/dig, entity-use/action or held-slot
     * values. Context-dependent decisions are deliberately not made here.
     */
    public static boolean isAllowed(NPacket packet) {
        if (packet == null) {
            return false;
        }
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
        if (packet instanceof NPacketPlayInEntityAction) {
            NPacketPlayInEntityAction action = (NPacketPlayInEntityAction) packet;
            return action.entityId >= 0 && action.action != null;
        }
        if (packet instanceof NPacketPlayInBlockDig) {
            NPacketPlayInBlockDig dig = (NPacketPlayInBlockDig) packet;
            return dig.action != null && dig.pos != null && dig.face != null;
        }
        if (packet instanceof NPacketPlayInUseEntity) {
            return isValidEntityUse((NPacketPlayInUseEntity) packet);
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
        // Pre-1.21 protocols carry a face and normalized hit vector.
        return packet.face != null
                && isNormalizedHitCoordinate(packet.cursorX)
                && isNormalizedHitCoordinate(packet.cursorY)
                && isNormalizedHitCoordinate(packet.cursorZ);
    }

    private static boolean isValidEntityUse(NPacketPlayInUseEntity packet) {
        if (packet.entityId < 0 || packet.action == null) {
            return false;
        }
        switch (packet.action) {
            case ATTACK:
                return packet.hand == null && packet.vector == null;
            case INTERACT:
                return packet.hand != null && packet.vector == null;
            case INTERACT_AT:
                return packet.hand != null && packet.vector != null
                        && Double.isFinite(packet.vector.getX())
                        && Double.isFinite(packet.vector.getY())
                        && Double.isFinite(packet.vector.getZ());
            default:
                return false;
        }
    }

    private static boolean isNormalizedHitCoordinate(float value) {
        return Float.isFinite(value) && value >= 0.0F && value <= 1.0F;
    }

    private static boolean isCoordinate(double value) {
        return Double.isFinite(value) && Math.abs(value) <= MAX_ABSOLUTE_COORDINATE;
    }
}
