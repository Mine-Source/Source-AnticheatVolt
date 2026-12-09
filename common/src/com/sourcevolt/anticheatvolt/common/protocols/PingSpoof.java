package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys.PINGSPOOF;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInKeepAlive;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutKeepAlive;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.PingSpoofData;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData.DataType;
import com.sourcevolt.anticheatvolt.universal.verif.data.DataCounter;
import com.sourcevolt.anticheatvolt.universal.verif.data.LongDataCounter;

public class PingSpoof extends Cheat implements Listeners {

	public static final DataType<Long> PLAYER_PING = new DataType<Long>("player_ping", "Ping", LongDataCounter::new);
	
	public PingSpoof() {
		super(PINGSPOOF, CheatCategory.PLAYER, Materials.SPONGE, PingSpoofData::new, CheatDescription.VERIF);
	}

	@Check(name = "packet", description = "Check for packet order", conditions = CheckConditions.NO_ON_BEDROCK)
	public void onPacket(PacketEvent e, NegativityPlayer np) {}
	
	@EventListener
	public void onPacketSent(PacketSendEvent e) {
		NPacket packet = e.getPacket();
		if(packet.getPacketType().equals(PacketType.Server.KEEP_ALIVE)) {
			PingSpoofData data = NegativityPlayer.getNegativityPlayer(e.getPlayer()).getCheckData(this);
			data.pingId = ((NPacketPlayOutKeepAlive) packet).time;
			data.pingTime = System.currentTimeMillis();
		}
	}
	
	@EventListener
	public void onPacketReceive(PacketReceiveEvent e) {
		NPacket packet = e.getPacket();
		if(packet.getPacketType().equals(PacketType.Client.KEEP_ALIVE)) {
			NPacketPlayInKeepAlive keepAlive = (NPacketPlayInKeepAlive) packet;
			PingSpoofData data = NegativityPlayer.getNegativityPlayer(e.getPlayer()).getCheckData(this);
			if(data.pingId == keepAlive.time && data.pingId != 0) {
				recordData(e.getPlayer().getUniqueId(), PLAYER_PING, System.currentTimeMillis() - data.pingTime);
			}
		}
	}
	
	@Override
	public String makeVerificationSummary(VerifData data, NegativityPlayer np) {
		DataCounter<Long> counters = data.getData(PLAYER_PING);
		return ChatColor.color("Latency (Sum/Min/Max) : " + counters.getAverage() + "/" + counters.getMin() + "/" + counters.getMax());
	}
}
