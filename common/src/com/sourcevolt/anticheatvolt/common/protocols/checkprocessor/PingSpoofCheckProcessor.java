package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

import java.io.IOException;
import java.util.Random;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInPong;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutKeepAlive;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutPing;
import com.sourcevolt.anticheatvolt.api.protocols.CheckProcessor;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatHover;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;

public class PingSpoofCheckProcessor implements CheckProcessor {

	private static final Random R = new Random();
	
	private final Cheat c = Cheat.forKey(CheatKeys.PINGSPOOF);
	private final NegativityPlayer np;
	private final LongList waitingIds = new LongArrayList();
	private final Long2LongMap timeById = new Long2LongOpenHashMap();
	private NPacketPlayOutKeepAlive lastKeepAliveSent = null;
	
	public PingSpoofCheckProcessor(NegativityPlayer np) {
		this.np = np;
	}
	
	@Override
	public void handlePacketSent(PacketSendEvent e) {
		if(!np.hasDetectionActive(c) || !c.checkActive("packet"))
			return;
		NPacket packet = e.getPacket();
		if(packet.getPacketType().equals(PacketType.Server.KEEP_ALIVE)) {
			long pingId = R.nextInt(50000);
			waitingIds.add(pingId);
			timeById.put(pingId, System.currentTimeMillis());
			lastKeepAliveSent = (NPacketPlayOutKeepAlive) packet;
			e.getPlayer().queuePacket(new NPacketPlayOutPing(pingId)); // send ping packet
		}
	}
	
	@Override
	public void handlePacketReceived(PacketReceiveEvent e) {
		if(!np.hasDetectionActive(c) || !c.checkActive("packet"))
			return;
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		if(packet.getPacketType().equals(PacketType.Client.KEEP_ALIVE)) {
			lastKeepAliveSent = null;
		} else if(packet instanceof NPacketPlayInPong || packet.getPacketType().equals(PacketType.Client.PONG)) {
			NPacketPlayInPong pong = (NPacketPlayInPong) packet;
			if(lastKeepAliveSent == null)// already received
				return;
			if(waitingIds.rem(pong.id)) { // is good id
				Long packetTime = timeById.remove(pong.id);
				long realPing = System.currentTimeMillis() - packetTime;
				long reliability = p.getPing() > realPing ? p.getPing() - realPing : realPing - p.getPing(); // check if ping isn't updated yet
				long amount = (isReachable(p, p.getPing()) ? 5 : 1) * reliability / 100;
				if(amount == 0)
					amount = 1;
				Negativity.alertMod(ReportType.WARNING, p, c, UniversalUtils.parseInPorcent(reliability), "packet", "Ping: " + p.getPing() + ", real: " + realPing, new CheatHover.Literal("Real ping seems to be: " + realPing), amount);
			}
		}
	}
	
	private boolean isReachable(Player p, long ping) {
		try {
			return p.getAddress().getAddress().isReachable((int) ping + 50);
		} catch (IOException e1) {
			e1.printStackTrace();
		}
		return false;
	}
}
