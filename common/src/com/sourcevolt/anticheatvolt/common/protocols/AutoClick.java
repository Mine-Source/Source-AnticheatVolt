package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig.DigAction;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData.DataType;
import com.sourcevolt.anticheatvolt.universal.verif.data.DataCounter;
import com.sourcevolt.anticheatvolt.universal.verif.data.IntegerDataCounter;

public class AutoClick extends Cheat {

	public static final DataType<Integer> CLICKS = new DataType<Integer>("clicks", "Clicks",
			() -> new IntegerDataCounter());

	public AutoClick() {
		super(CheatKeys.AUTO_CLICK, CheatCategory.COMBAT, Materials.FISHING_ROD, EmptyData::new,
				CheatDescription.VERIF);
	}

	@Check(name = "count", description = "Count click 1 by 1")
	public void onInteract(PacketReceiveEvent e, VoltPlayer np) {
		if (!e.hasPlayer())
			return;
		Player p = e.getPlayer();
		PacketType type = e.getPacket().getPacketType();
		if (type.equals(PacketType.Client.USE_ENTITY)) {
			np.entityClick++;
		} else if (type.equals(PacketType.Client.BLOCK_DIG)) {
			NPacketPlayInBlockDig dig = (NPacketPlayInBlockDig) e.getPacket();
			if (dig.action.equals(DigAction.START_DIGGING))
				np.leftBlockClick++;
			else if (dig.action.equals(DigAction.CANCEL_DIGGING))
				np.leftCancelled++;
			else if (dig.action.equals(DigAction.FINISHED_DIGGING))
				np.leftFinished++;
		} else if (type.equals(PacketType.Client.BLOCK_PLACE)) {
			np.rightBlockClick++;
		}
		int click = np.getClick();
		int ping = p.getPing(), clickPinged = click - (ping / 9);
		if (clickPinged > getConfig().getInt("click_alert", 20)) {
			if (SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(click * 2.5), "count",
					"Clicks: " + click + ", pinged: " + clickPinged + ". Detailed: entity: " + np.entityClick
							+ ", block start/cancel/finish: " + np.leftBlockClick + "/" + np.leftCancelled + "/"
							+ np.leftFinished + ", place: " + np.rightBlockClick + " Last: " + np.lastClick
							+ "; Record: " + np.getAccount().getMostClicksPerSecond(),
					hoverMsg("main", "%click%", click)) && isSetBack())
				e.setCancelled(true);
		}
	}

	@Override
	public String makeVerificationSummary(VerifData data, VoltPlayer np) {
		int currentClick = np.getClick();
		DataCounter<Integer> counter = data.getData(CLICKS);
		counter.add(currentClick);
		if (counter.getMax() == 0)
			return null;
		return ChatColor.color("&aCurrent&7/&cMaximum&7/&6Average&7: &a" + currentClick + "&7/&c" + counter.getMax()
				+ "&7/&6" + counter.getAverage() + " &7clicks");
	}
}
