package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import org.junit.jupiter.api.Test;

class ProxyConnectMessageTest {

    @Test
    void roundTripsThroughTheSharedMessageCodec() throws IOException {
        ProxyConnectMessage original = new ProxyConnectMessage("survival-01");

        NegativityMessage decoded = NegativityMessagesManager.readMessage(
                NegativityMessagesManager.writeMessage(original));

        assertInstanceOf(ProxyConnectMessage.class, decoded);
        assertEquals("survival-01", ((ProxyConnectMessage) decoded).getServerName());
    }

    @Test
    void rejectsInvalidServerNames() {
        assertThrows(IllegalArgumentException.class, () -> new ProxyConnectMessage(""));
        assertThrows(IllegalArgumentException.class, () -> new ProxyConnectMessage("x".repeat(129)));
    }
}
