package com.sourcevolt.anticheatvolt.api.packets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockPlace;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.block.BlockFace;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity;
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
    void rejectsInvalidHotbarSlot() {
        NPacketPlayInHeldItemSlot packet = new NPacketPlayInHeldItemSlot();
        packet.slot = 9;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsInvalidBlockHitVector() {
        NPacketPlayInBlockPlace packet = new NPacketPlayInBlockPlace();
        packet.hand = com.sourcevolt.anticheatvolt.api.inventory.Hand.MAIN;
        packet.cursorX = 1.25F;
        packet.cursorY = 0.5F;
        packet.cursorZ = 0.5F;

        // A null block position selects the modern rotation-based packet form.
        packet.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(0, 64, 0);
        packet.face = BlockFace.UP;
        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsNonFiniteModernBlockUseRotation() {
        NPacketPlayInBlockPlace packet = new NPacketPlayInBlockPlace();
        packet.hand = com.sourcevolt.anticheatvolt.api.inventory.Hand.MAIN;
        packet.yaw = Float.NaN;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }


    @Test
    void acceptsValidLegacyAndModernBlockUseForms() {
        NPacketPlayInBlockPlace legacy = new NPacketPlayInBlockPlace();
        legacy.hand = com.sourcevolt.anticheatvolt.api.inventory.Hand.MAIN;
        legacy.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(0, 64, 0);
        legacy.face = BlockFace.UP;
        legacy.cursorX = 0.5F;
        legacy.cursorY = 0.5F;
        legacy.cursorZ = 0.5F;
        assertTrue(PacketPreflightPolicy.isAllowed(legacy));

        NPacketPlayInBlockPlace modern = new NPacketPlayInBlockPlace();
        modern.hand = com.sourcevolt.anticheatvolt.api.inventory.Hand.MAIN;
        modern.yaw = 90.0F;
        modern.pitch = 45.0F;
        assertTrue(PacketPreflightPolicy.isAllowed(modern));
    }

    @Test
    void rejectsInvalidLegacyBlockFace() {
        NPacketPlayInBlockPlace packet = new NPacketPlayInBlockPlace();
        packet.hand = com.sourcevolt.anticheatvolt.api.inventory.Hand.MAIN;
        packet.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(0, 64, 0);
        packet.face = null;
        packet.cursorX = 0.5F;
        packet.cursorY = 0.5F;
        packet.cursorZ = 0.5F;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void acceptsValidEntityAttackPacket() {
        NPacketPlayInUseEntity packet = new NPacketPlayInUseEntity();
        packet.entityId = 42;
        packet.action = NPacketPlayInUseEntity.EnumEntityUseAction.ATTACK;

        assertTrue(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsEntityInteractionWithNonFiniteHitVector() {
        NPacketPlayInUseEntity packet = new NPacketPlayInUseEntity();
        packet.entityId = 42;
        packet.action = NPacketPlayInUseEntity.EnumEntityUseAction.INTERACT_AT;
        packet.hand = com.sourcevolt.anticheatvolt.api.inventory.Hand.MAIN;
        packet.vector = new Vector(Double.NaN, 0.0D, 0.0D);

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void rejectsNegativeEntityIdsAndNullPackets() {
        NPacketPlayInUseEntity packet = new NPacketPlayInUseEntity();
        packet.entityId = -1;
        packet.action = NPacketPlayInUseEntity.EnumEntityUseAction.ATTACK;

        assertFalse(PacketPreflightPolicy.isAllowed(packet));
        assertFalse(PacketPreflightPolicy.isAllowed(null));
    }

    @Test
    void rejectsEntityActionPacketsWithoutAnActionOrWithNegativeEntityIds() {
        NPacketPlayInEntityAction missingAction = new NPacketPlayInEntityAction();
        missingAction.entityId = 42;
        assertFalse(PacketPreflightPolicy.isAllowed(missingAction));

        NPacketPlayInEntityAction negativeEntity = new NPacketPlayInEntityAction();
        negativeEntity.entityId = -1;
        negativeEntity.action = NPacketPlayInEntityAction.EnumPlayerAction.START_SPRINTING;
        assertFalse(PacketPreflightPolicy.isAllowed(negativeEntity));
    }

    @Test
    void rejectsBlockDigPacketsWithMissingActionPositionOrFace() {
        NPacketPlayInBlockDig missingAction = new NPacketPlayInBlockDig();
        missingAction.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(0, 64, 0);
        missingAction.face = BlockFace.UP;
        assertFalse(PacketPreflightPolicy.isAllowed(missingAction));

        NPacketPlayInBlockDig missingFace = new NPacketPlayInBlockDig();
        missingFace.action = NPacketPlayInBlockDig.DigAction.START_DIGGING;
        missingFace.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(0, 64, 0);
        assertFalse(PacketPreflightPolicy.isAllowed(missingFace));
    }

    @Test
    void acceptsBlockDigWithUnspecifiedSignedFace() {
        NPacketPlayInBlockDig packet = new NPacketPlayInBlockDig();
        packet.action = NPacketPlayInBlockDig.DigAction.START_DIGGING;
        packet.pos = new com.sourcevolt.anticheatvolt.api.block.BlockPosition(0, 64, 0);
        packet.face = BlockFace.SELF;

        assertTrue(PacketPreflightPolicy.isAllowed(packet));
    }

    @Test
    void allowsUnknownAndNonMovementPackets() {
        NPacketPlayInHeldItemSlot packet = new NPacketPlayInHeldItemSlot();
        packet.slot = 8;
        assertTrue(PacketPreflightPolicy.isAllowed(packet));
    }
}
