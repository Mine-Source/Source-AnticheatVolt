package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.inventory.PlayerInventory;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockPlace;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;
import com.sourcevolt.anticheatvolt.api.protocols.CheckProcessor;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatHover;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class ScaffoldRiseCheckProcessor implements CheckProcessor {

	private static final int MAX_PROOFS = 64;
	private static final int MAX_INVALID_SAMPLES = 1_000;

	private final Cheat c = Cheat.forKey(CheatKeys.SCAFFOLD);
	private final NegativityPlayer np;
	private long lastValid = 0, lastInvalid = 0;
	private double speed = 0.0;
	private int amountInvalid = 0;
	private RiseCheckState state = RiseCheckState.UNKNOW;
	public int amount = 0; // alert information
	public List<String> proofs = new ArrayList<>();
	private NPacketPlayInFlying lastFlying = null;

	public ScaffoldRiseCheckProcessor(NegativityPlayer np) {
		this.np = np;
	}

	@Override
	public void handlePacketReceived(PacketReceiveEvent e) {
		if(!np.hasDetectionActive(c) || !c.checkActive("rise-slot"))
			return;
		
		Player p = e.getPlayer();
		NPacket pa = e.getPacket();
		if(pa.getPacketType().equals(PacketType.Client.HELD_ITEM_SLOT)) {
			NPacketPlayInHeldItemSlot held = (NPacketPlayInHeldItemSlot) pa;
			int possibleSlot = -1;
			PlayerInventory inv = p.getInventory();
			for (int slot = 0; slot < inv.getSize(); slot++) {
				ItemStack candidate = inv.get(slot);
				if (candidate != null && candidate.getType().isSolid()) {
					possibleSlot = slot;
					break;
				}
			}
			if(possibleSlot == held.slot) { // select first with block
				setState(amountInvalid > 0 ? RiseCheckState.SLOT_CHANGE_INVALID : RiseCheckState.SLOT_CHANGE_VALID);
			} else
				setState(RiseCheckState.SLOT_CHANGE_BASIC);
			Adapter.getAdapter().debug(Debug.CHECK, "Slots: " + held.slot + ", possible: " + possibleSlot + ", old: " + inv.getHeldItemSlot() + ", invalid: " + amountInvalid + ", times v/inv: " + (System.currentTimeMillis() - lastValid) + "/" + (System.currentTimeMillis() - lastInvalid));

			if(!proofs.isEmpty()) {
				String last = proofs.get(proofs.size() - 1);
				proofs.clear();
				proofs.add(last);
			}
			addProof(System.currentTimeMillis() + ": Change slot: " + held.slot + ", invalid: " + amountInvalid + ", times v/inv: " + (System.currentTimeMillis() - lastValid) + "/" + (System.currentTimeMillis() - lastInvalid));
			
			amount = 0;
			amountInvalid = 0;
		} else if(pa.getPacketType().isFlyingPacket()) {
			NPacketPlayInFlying flying = (NPacketPlayInFlying) pa;
			if(lastFlying == null)
				lastFlying = flying; // prevent NPE
			if(!flying.hasLook) {
				if(flying.hasPos)
					lastFlying = flying;
				return;
			}
			speed = flying.hasPos && lastFlying.hasPos ? lastFlying.getLocation(p.getWorld()).distance(flying.getLocation(p.getWorld())) : speed;
			String sloc = ", dis: " + String.format(Locale.ROOT, "%.3f", speed) + ": " + amount + " (" + amountInvalid + "%), { \"yaw\": " + String.format(Locale.ROOT, "%.3f", flying.yaw) + ", \"pitch\": " + String.format(Locale.ROOT, "%.3f", flying.pitch) + ", \"sprint\": " + (p.isSprinting() ? 1 : 0) +  "}, ";
			if(flying.pitch > 65) { // looking strangely
				lastInvalid = System.currentTimeMillis();
				String proofLine = "Seems fucking strange: ";
				if(state == RiseCheckState.VALID) {
					proofLine = "Just became invalid: ";
				} else if(state == RiseCheckState.SLOT_CHANGE_INVALID || state == RiseCheckState.SLOT_CHANGE_VALID || state == RiseCheckState.INVALID) {
					if(amountInvalid % 10 == 0)
						proofLine = "Strange guy: ";
					else
						proofLine = "";
					amountInvalid = Math.min(MAX_INVALID_SAMPLES, amountInvalid + 1);
				}
				//Adapter.getAdapter().debug(proofLine + amountInvalid + sloc);
				addProof(proofLine + " { \"yaw\": " + String.format(Locale.ROOT, "%.3f", flying.yaw) + ", \"pitch\": " + String.format(Locale.ROOT, "%.3f", flying.pitch) + ", \"sprint\": " + (p.isSprinting() ? 1 : 0) + "} ");
				setState(RiseCheckState.INVALID);
				if (p.isSprinting())
					amount = Math.min(MAX_INVALID_SAMPLES, amount + amountInvalid);
				if ((System.currentTimeMillis() - lastValid) > 1000)
					amount = Math.min(MAX_INVALID_SAMPLES, amount + amountInvalid);
			} else {
				lastValid = System.currentTimeMillis();
				if(state == RiseCheckState.SLOT_CHANGE_INVALID) {
					Adapter.getAdapter().debug(Debug.CHECK, "CHEAT !!! " + amountInvalid + " / " + amount + sloc);
					addProof(System.currentTimeMillis() + ": Cheat ! Is that clear now ? " + sloc);
				} else if(state == RiseCheckState.INVALID) {
					addProof(System.currentTimeMillis() + ": Now valid, before wasn't: " + amountInvalid + sloc);
					Adapter.getAdapter().debug(Debug.CHECK, "Now valid, before wasn't: " + amountInvalid + sloc);
					amountInvalid = 0;
				}
				setState(RiseCheckState.VALID);
			}
			lastFlying = flying;
		} else if(pa.getPacketType().equals(PacketType.Client.BLOCK_PLACE)) {
			NPacketPlayInBlockPlace place = (NPacketPlayInBlockPlace) pa;
			if(place.hasLocation()) {
				Location loc = p.getLocation();
				if(place.getBlockX() == loc.getBlockX() && place.getBlockY() == loc.getBlockY() - 1 && place.getBlockZ() == loc.getBlockZ()) {
					if(amountInvalid > 40 && speed >= p.getWalkSpeed()) // if lot of invalid changes and go fast
						Negativity.alertMod(ReportType.WARNING, p, c, UniversalUtils.parseInPorcent(amountInvalid), "rise-slot", proofs.toString(), new CheatHover.Literal("Pitch: " + lastFlying.pitch), Math.max(1, amount));
					else
						Adapter.getAdapter().debug(Debug.CHECK, "Amount invalid: " + amountInvalid);
				}
			}
		}
	}

	private void addProof(String proof) {
		if (proofs.size() >= MAX_PROOFS) {
			proofs.remove(0);
		}
		proofs.add(proof);
	}

	private void setState(RiseCheckState state) {
		if(this.state != state)
			Adapter.getAdapter().debug(Debug.CHECK, "new state: " + state.name() + " (old: " + this.state.name() + ")");
		this.state = state;
	}
	
	public static enum RiseCheckState {
		VALID, INVALID, SLOT_CHANGE_VALID, SLOT_CHANGE_INVALID, SLOT_CHANGE_BASIC, UNKNOW;
	}
}
