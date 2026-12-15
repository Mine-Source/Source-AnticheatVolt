package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Base of all sourceanticheatvolt plugin messages
 */
public interface VoltMessage {

	/**
	 * Get the sourceanticheatvolt message ID
	 * 
	 * @return the sourceanticheatvolt message ID
	 */
	byte messageId();

	/**
	 * Read the message from the input stream
	 * 
	 * @param input the input stream which contains the sourceanticheatvolt message
	 * @throws IOException if there is an exception
	 */
	void readFrom(DataInputStream input) throws IOException;

	/**
	 * Write the message from the input stream
	 * 
	 * @param output the output stream which contains the sourceanticheatvolt message
	 * @throws IOException if there is an exception
	 */
	void writeTo(DataOutputStream output) throws IOException;
}
