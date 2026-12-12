package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

/** Modern server-to-client entity position synchronization packet. */
public final class NPacketPlayOutEntityPositionSync implements NPacketPlayOut {
    public int entityId;
    public double x, y, z;
    public double deltaX, deltaY, deltaZ;
    public float yaw, pitch;
    public boolean onGround;

    @Override
    public void read(PacketSerializer serializer, Version version) {
        this.entityId = serializer.readVarInt();
        this.x = serializer.readDouble();
        this.y = serializer.readDouble();
        this.z = serializer.readDouble();
        this.deltaX = serializer.readDouble();
        this.deltaY = serializer.readDouble();
        this.deltaZ = serializer.readDouble();
        this.yaw = serializer.readFloat();
        this.pitch = serializer.readFloat();
        this.onGround = serializer.readBoolean();
    }

    @Override
    public PacketType getPacketType() {
        return PacketType.Server.ENTITY_POSITION_SYNC;
    }
}
