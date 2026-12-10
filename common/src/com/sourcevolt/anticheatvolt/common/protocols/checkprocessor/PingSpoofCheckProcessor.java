package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInPong;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutKeepAlive;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutPing;
import com.sourcevolt.anticheatvolt.api.protocols.CheckProcessor;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatHover;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;


public class PingSpoofCheckProcessor implements CheckProcessor {

	private static final int MAX_PENDING_PINGS = 32;
	private static final long PING_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(15);

	private final Cheat c = Cheat.forKey(CheatKeys.PINGSPOOF);
	private final VoltPlayer np;
	private final Map<Long, Long> pendingPings = new LinkedHashMap<>();
	private NPacketPlayOutKeepAlive lastKeepAliveSent = null;
	private int suspiciousSamples;
	
	public PingSpoofCheckProcessor(VoltPlayer np) {
		this.np = np;
	}
	
	@Override
	public void handlePacketSent(PacketSendEvent e) {
		if(!np.hasDetectionActive(c) || !c.checkActive("packet"))
			return;
		NPacket packet = e.getPacket();
		if (packet.getPacketType().equals(PacketType.Server.KEEP_ALIVE)) {
			long now = System.nanoTime();
			pruneExpired(now);
			if (pendingPings.size() >= MAX_PENDING_PINGS) {
				return;
			}
			long pingId = createPingId(e.getPlayer());
			if (pingId == Long.MIN_VALUE) {
				return;
			}
			pendingPings.put(pingId, now);
			lastKeepAliveSent = (NPacketPlayOutKeepAlive) packet;
			e.getPlayer().queuePacket(new NPacketPlayOutPing(pingId));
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
			pruneExpired(System.nanoTime());
			Long sentAt = pendingPings.remove(pong.id);
			if (sentAt != null) {
				long realPing = Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - sentAt));
				long reportedPing = p.getPing();
				if (reportedPing <= 0) {
					return;
				}
				long reliability = Math.abs(realPing - reportedPing);
				// The platform ping is an estimate and can lag behind a fresh sample.
				// Require repeated, very large deviations instead of one noisy RTT.
				long threshold = Math.max(250L, reportedPing * 2L);
				if (reliability <= threshold) {
					suspiciousSamples = 0;
					return;
				}
				if (++suspiciousSamples < 3) {
					return;
				}
				suspiciousSamples = 0;
				long amount = Math.max(1L, Math.min(5L, reliability / 250L));
				SourceAnticheatVolt.alertMod(ReportType.WARNING, p, c,
						UniversalUtils.parseInPorcent(Math.min(100L, reliability * 100L / Math.max(1L, realPing))),
						"packet", "Reported ping: " + reportedPing + ", measured RTT: " + realPing,
						new CheatHover.Literal("Repeated RTT deviation: " + reliability + " ms"), amount);
			}
		}
	}
	
	/**
	 * Creates an ID compatible with the wire representation used by each protocol.
	 * Legacy transaction acknowledgements carry only an 8-bit action value.
	 */
	private long createPingId(Player player) {
		com.sourcevolt.anticheatvolt.universal.Version version = player.getPlayerVersion();
		if (version == null) {
			return Long.MIN_VALUE;
		}
		boolean modern = version.isNewerOrEquals(com.sourcevolt.anticheatvolt.universal.Version.V1_17);
		int legacyBound = version.isNewerOrEquals(com.sourcevolt.anticheatvolt.universal.Version.V1_9) ? 256 : 128;
		for (int attempt = 0; attempt < legacyBound; attempt++) {
			long candidate = modern ? ThreadLocalRandom.current().nextInt()
					: ThreadLocalRandom.current().nextInt(legacyBound);
			if (!pendingPings.containsKey(candidate)) {
				return candidate;
			}
		}
		return Long.MIN_VALUE;
	}

	private void pruneExpired(long now) {
		Iterator<Map.Entry<Long, Long>> iterator = pendingPings.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<Long, Long> entry = iterator.next();
			if (now - entry.getValue() > PING_TIMEOUT_NANOS) {
				iterator.remove();
			}
		}
	}

	@Override
	public void stop() {
		pendingPings.clear();
		suspiciousSamples = 0;
		lastKeepAliveSent = null;
	}
}
