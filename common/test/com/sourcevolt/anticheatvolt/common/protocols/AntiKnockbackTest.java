package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;

class AntiKnockbackTest {

    @Test
    void blockFractionUsesFloorSemanticsAtNegativeCoordinates() {
        org.junit.jupiter.api.Assertions.assertEquals(0.8D, AntiKnockback.getBlockFraction(-1.2D), 1.0E-9D);
        org.junit.jupiter.api.Assertions.assertEquals(0.2D, AntiKnockback.getBlockFraction(-1.8D), 1.0E-9D);
        org.junit.jupiter.api.Assertions.assertEquals(0.7D, AntiKnockback.getBlockFraction(4.7D), 1.0E-9D);
    }

    @Test
    void acceptsNegativeOneAsAValidVelocityAndRejectsMalformedPackets() {
        assertTrue(AntiKnockback.isUsableVelocityPacket(12, -1.0D));
        assertTrue(AntiKnockback.isUsableVelocityPacket(12, 0.0D));
        assertFalse(AntiKnockback.isUsableVelocityPacket(-1, 0.2D));
        assertFalse(AntiKnockback.isUsableVelocityPacket(12, Double.NaN));
        assertFalse(AntiKnockback.isUsableVelocityPacket(12, Double.POSITIVE_INFINITY));
    }

    @Test
    void onlyEnvironmentalConditionsBypassVerticalKnockbackCheck() {
        assertFalse(AntiKnockback.hasEnvironmentalBypass(false, false, false));
        assertTrue(AntiKnockback.hasEnvironmentalBypass(true, false, false));
        assertTrue(AntiKnockback.hasEnvironmentalBypass(false, true, false));
        assertTrue(AntiKnockback.hasEnvironmentalBypass(false, false, true));
    }

    @Test
    void processesVelocityPacketsOnlyWhenTheCheckIsEnabled() {
        assertTrue(AntiKnockback.shouldProcessVelocityPacket(PacketType.Server.ENTITY_VELOCITY, true));
        assertFalse(AntiKnockback.shouldProcessVelocityPacket(PacketType.Server.ENTITY_VELOCITY, false));
        assertFalse(AntiKnockback.shouldProcessVelocityPacket(PacketType.Server.KEEP_ALIVE, true));
    }
}
