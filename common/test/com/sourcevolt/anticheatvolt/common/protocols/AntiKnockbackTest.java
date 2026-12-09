package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;

class AntiKnockbackTest {

    @Test
    void processesVelocityPacketsOnlyWhenTheCheckIsEnabled() {
        assertTrue(AntiKnockback.shouldProcessVelocityPacket(PacketType.Server.ENTITY_VELOCITY, true));
        assertFalse(AntiKnockback.shouldProcessVelocityPacket(PacketType.Server.ENTITY_VELOCITY, false));
        assertFalse(AntiKnockback.shouldProcessVelocityPacket(PacketType.Server.KEEP_ALIVE, true));
    }
}
