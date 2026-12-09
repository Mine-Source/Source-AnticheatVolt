package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Requests a player transfer through the Velocity proxy. */
public final class ProxyConnectMessage implements NegativityMessage {

    public static final byte MESSAGE_ID = 13;
    private String serverName;

    public ProxyConnectMessage() {
    }

    public ProxyConnectMessage(String serverName) {
        if (serverName == null || serverName.isBlank() || serverName.length() > 128) {
            throw new IllegalArgumentException("Invalid Velocity server name");
        }
        this.serverName = serverName;
    }

    @Override
    public byte messageId() {
        return MESSAGE_ID;
    }

    @Override
    public void readFrom(DataInputStream input) throws IOException {
        serverName = input.readUTF();
        if (serverName.isBlank() || serverName.length() > 128) {
            throw new IOException("Invalid Velocity server name in proxy-connect message");
        }
    }

    @Override
    public void writeTo(DataOutputStream output) throws IOException {
        if (serverName == null || serverName.isBlank() || serverName.length() > 128) {
            throw new IOException("Invalid Velocity server name in proxy-connect message");
        }
        output.writeUTF(serverName);
    }

    public String getServerName() {
        return serverName;
    }
}
