package com.sourcevolt.anticheatvolt.api.packets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInPositionLook;

class PacketPreflightPolicyTest {

    @Test
    void acceptsFiniteMovementWithinWorldCoordinateEnvelope() {
        NPacketPlayInPositionLook packet = new NPacketPlayInPositionLook();
        packet.hasPos = true;
        packet.hasLook = true;
        packet.x = 29_999_984.0D;
        packet.y = 320.0D;
        packet.z = -29_999_984.0D;
        packet.yaw = 180.0F;
        packet.pitch = -90.0F;

        assertTrue(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsNonFiniteCoordinates() {
        NPacketPlayInFlying packet = new NPacketPlayInFlying();
        packet.hasPos = true;
        packet.x = Double.NaN;
        packet.y = 64.0D;
        packet.z = 0.0D;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsCoordinatesOutsideWorldEnvelope() {
        NPacketPlayInFlying packet = new NPacketPlayInFlying();
        packet.hasPos = true;
        packet.x = 32_000_001.0D;
        packet.y = 64.0D;
        packet.z = 0.0D;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsNonFiniteRotation() {
        NPacketPlayInFlying packet = new NPacketPlayInFlying();
        packet.hasLook = true;
        packet.yaw = Float.POSITIVE_INFINITY;
        packet.pitch = 0.0F;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void ignoresUnknownAndNonMovementPackets() {
        assertTrue(PacketPreflightPolicy.isAllowed(new NPacketPlayInHeldItemSlot()));
    }
}
