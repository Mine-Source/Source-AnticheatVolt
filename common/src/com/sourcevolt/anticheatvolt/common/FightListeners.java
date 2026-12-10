package com.sourcevolt.anticheatvolt.common;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerDamageEntityEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerDamagedByEntityEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerDeathEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerItemConsumeEvent;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;
import com.sourcevolt.anticheatvolt.universal.Adapter;

public class FightListeners implements Listeners {


	@EventListener
	public void onEntityDamageByEntity(PlayerDamagedByEntityEvent e) {
		if(e.getDamager() instanceof Player)
			VoltPlayer.getVoltPlayer((Player) e.getDamager()).fight();
		VoltPlayer.getVoltPlayer(e.getPlayer()).fight();
	}
	
	@EventListener
	public void onEntityDamageByEntity(PlayerDamageEntityEvent e) {
		if(e.getDamaged() instanceof Player)
			VoltPlayer.getVoltPlayer((Player) e.getDamaged()).fight();
		VoltPlayer.getVoltPlayer(e.getPlayer()).fight();
	}

	@EventListener
	public void onPlayerConsume(PlayerItemConsumeEvent e) {
		manageFightBetweenTwoPlayers(e.getPlayer(), 10);
	}
	
	@EventListener
	public void onPlayerItemHeld(PacketReceiveEvent e) {
		NPacket packet = e.getPacket();
		if(!(packet instanceof NPacketPlayInHeldItemSlot))
			return;
		Player p = (Player) e.getPlayer();
		NPacketPlayInHeldItemSlot held = (NPacketPlayInHeldItemSlot) packet;
		ItemStack item = p.getInventory().get(held.slot);
		if(item == null)
			return;
		String name = item.getType().getId().toUpperCase();
		if(name.contains("SWORD") || name.contains("AXE") || name.contains("APPLE") || name.contains("BOW") || name.contains("POTION"))
			manageFightBetweenTwoPlayers(p, 15);
	}
	
	@EventListener
	public void onDeath(PlayerDeathEvent e) {
		VoltPlayer.getVoltPlayer(e.getPlayer()).unfight();
	}
	
	/*@EventListener
	public void blowUp(EntityExplodeEvent e) {
		if(!e.getEntityType().equals(EntityType.PRIMED_TNT))
			return;
		Location loc = e.getLocation();
		Utils.getOnlinePlayers().stream().filter((p) -> loc.getWorld().equals(p.getWorld()) && loc.distance(p.getLocation()) < 5).forEach((p) -> VoltPlayer.getCached(p.getUniqueId()).fight());
	}*/
	
	private void manageFightBetweenTwoPlayers(Player p, int maxDistance) {
		VoltPlayer np = VoltPlayer.getVoltPlayer(p);
		for(Player pl : Adapter.getAdapter().getOnlinePlayers()) {
			if(pl == p)
				continue;
			VoltPlayer npOther = VoltPlayer.getVoltPlayer(pl);
			if(npOther.isInFight && np.isInFight)
				continue;
			if(pl.getWorld().equals(p.getWorld())) {
				if(pl.getLocation().distance(p.getLocation()) < maxDistance) {
					np.fight();
					npOther.fight();
				}
			}
		}
	}
}
