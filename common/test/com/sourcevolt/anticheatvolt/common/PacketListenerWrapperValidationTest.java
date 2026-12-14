package com.sourcevolt.anticheatvolt.common;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInPong;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityEffect;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityVelocity;

class PacketListenerWrapperValidationTest {

    @Test
    void inboundFlyingTypeRequiresFlyingWrapper() {
        assertTrue(PacketListener.hasValidInboundWrapper(
                PacketType.Client.FLYING, new NPacketPlayInFlying()));
        assertFalse(PacketListener.hasValidInboundWrapper(PacketType.Client.FLYING, new Object()));
    }

    @Test
    void inboundPongTypeRequiresPongWrapper() {
        assertTrue(PacketListener.hasValidInboundWrapper(
                PacketType.Client.PONG, new NPacketPlayInPong()));
        assertFalse(PacketListener.hasValidInboundWrapper(PacketType.Client.PONG, new Object()));
    }

    @Test
    void outboundEffectAndVelocityTypesRequireTheirWrappers() {
        assertTrue(PacketListener.hasValidOutboundWrapper(
                PacketType.Server.ENTITY_EFFECT, new NPacketPlayOutEntityEffect()));
        assertFalse(PacketListener.hasValidOutboundWrapper(PacketType.Server.ENTITY_EFFECT, new Object()));

        assertTrue(PacketListener.hasValidOutboundWrapper(
                PacketType.Server.ENTITY_VELOCITY, new NPacketPlayOutEntityVelocity()));
        assertFalse(PacketListener.hasValidOutboundWrapper(PacketType.Server.ENTITY_VELOCITY, new Object()));
    }

    @Test
    void rejectsMissingTypeOrPayloadAndAllowsUnrelatedWrappers() {
        assertFalse(PacketListener.hasValidInboundWrapper(null, new Object()));
        assertFalse(PacketListener.hasValidInboundWrapper(PacketType.Client.PONG, null));
        assertFalse(PacketListener.hasValidOutboundWrapper(null, new Object()));
        assertFalse(PacketListener.hasValidOutboundWrapper(PacketType.Server.ENTITY_EFFECT, null));

        assertTrue(PacketListener.hasValidInboundWrapper(PacketType.Client.CHAT, new Object()));
        assertTrue(PacketListener.hasValidOutboundWrapper(PacketType.Server.CHAT, new Object()));
    }
}
