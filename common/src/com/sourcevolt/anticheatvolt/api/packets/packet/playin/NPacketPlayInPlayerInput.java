package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

/** Client input flags introduced as a dedicated packet in Minecraft 1.21.11. */
public final class NPacketPlayInPlayerInput implements NPacketPlayIn {
    public float forward;
    public float sideways;
    public boolean jumping;
    public boolean sneaking;
    public boolean sprinting;

    @Override
    public void read(PacketSerializer serializer, Version version) {
        int flags = serializer.readUnsignedByte();
        boolean forwards = (flags & (1 << 0)) != 0;
        boolean backwards = (flags & (1 << 1)) != 0;
        boolean left = (flags & (1 << 2)) != 0;
        boolean right = (flags & (1 << 3)) != 0;
        this.jumping = (flags & (1 << 4)) != 0;
        this.sneaking = (flags & (1 << 5)) != 0;
        this.sprinting = (flags & (1 << 6)) != 0;
        this.forward = forwards == backwards ? 0.0F : (forwards ? 1.0F : -1.0F);
        this.sideways = left == right ? 0.0F : (left ? 1.0F : -1.0F);
    }

    @Override
    public PacketType getPacketType() {
        return PacketType.Client.PLAYER_INPUT;
    }
}
