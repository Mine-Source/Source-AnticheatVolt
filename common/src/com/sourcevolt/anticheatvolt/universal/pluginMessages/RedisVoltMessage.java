package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

public class RedisVoltMessage implements VoltMessage {

	public static final byte MESSAGE_ID = 7;
	
	private String proxyId;
	private UUID uuid;
	private VoltMessage message;
	
	public RedisVoltMessage() {
		
	}
	
	public RedisVoltMessage(UUID uuid, String proxyId, VoltMessage message) {
		this.uuid = uuid;
		this.proxyId = proxyId;
		this.message = message;
	}
	
	public VoltMessage getMessage() {
		return message;
	}

	public UUID getUUID() {
		return uuid;
	}
	
	public String getProxyId() {
		return proxyId;
	}

	@Override
	public byte messageId() {
		return MESSAGE_ID;
	}

	@Override
	public void readFrom(DataInputStream input) throws IOException {
		uuid = UUID.fromString(input.readUTF());
		proxyId = input.readUTF();
		if (proxyId.isBlank() || proxyId.length() > 128) {
			throw new IOException("Invalid Redis proxy identifier");
		}
		byte nestedMessageId = input.readByte();
		java.util.function.Supplier<VoltMessage> supplier =
				VoltMessagesManager.MESSAGES_BY_ID.get(nestedMessageId);
		if (supplier == null || nestedMessageId == MESSAGE_ID) {
			throw new IOException("Invalid nested Redis message identifier: " + nestedMessageId);
		}
		message = supplier.get();
		message.readFrom(input);
	}

	@Override
	public void writeTo(DataOutputStream output) throws IOException {
		if (uuid == null || proxyId == null || proxyId.isBlank() || proxyId.length() > 128
				|| message == null || message.messageId() == MESSAGE_ID
				|| !VoltMessagesManager.MESSAGES_BY_ID.containsKey(message.messageId())) {
			throw new IOException("Invalid Redis sourceanticheatvolt message");
		}
		output.writeUTF(uuid.toString());
		output.writeUTF(proxyId);
		output.writeByte(message.messageId());
		message.writeTo(output);
	}
	
}
