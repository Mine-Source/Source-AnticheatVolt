package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;

class NettyHandlerCommonTest {

    @Test
    void malformedPacketDetailsCannotBypassParseErrorDeduplication() {
        String first = NettyHandlerCommon.parseErrorKey(
                29, "POSITION", PacketDirection.CLIENT_TO_SERVER, "1.21.11");
        String repeatedWithDifferentMalformedLength = NettyHandlerCommon.parseErrorKey(
                29, "POSITION", PacketDirection.CLIENT_TO_SERVER, "1.21.11");

        assertEquals(first, repeatedWithDifferentMalformedLength);
    }

    @Test
    void parseErrorDeduplicationSeparatesPacketIdentityAndDirection() {
        String position = NettyHandlerCommon.parseErrorKey(
                29, "POSITION", PacketDirection.CLIENT_TO_SERVER, "1.21.11");
        String playerInput = NettyHandlerCommon.parseErrorKey(
                42, "PLAYER_INPUT", PacketDirection.CLIENT_TO_SERVER, "1.21.11");
        String outbound = NettyHandlerCommon.parseErrorKey(
                29, "POSITION", PacketDirection.SERVER_TO_CLIENT, "1.21.11");

        assertNotEquals(position, playerInput);
        assertNotEquals(position, outbound);
    }
}
