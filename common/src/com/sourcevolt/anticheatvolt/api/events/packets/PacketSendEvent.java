package com.sourcevolt.anticheatvolt.api.events.packets;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;

/** Outbound packet event timestamped when the packet enters the server send path. */
public class PacketSendEvent extends PacketEvent {
    private final long timestampNanos;

    public PacketSendEvent(NPacket packet, Player p) {
        this(packet, p, System.nanoTime());
    }

    public PacketSendEvent(NPacket packet, Player p, long timestampNanos) {
        super(packet, p);
        this.timestampNanos = timestampNanos;
    }

    public long getTimestampNanos() {
        return timestampNanos;
    }
}
