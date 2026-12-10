package com.sourcevolt.anticheatvolt.common.server;

import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.EventPriority;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.block.BlockBreakEvent;
import com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketPreReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerCommandPreProcessEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerDamageEntityEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerToggleActionEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerToggleActionEvent.ToggleAction;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockDig.DigAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInChat;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity.EnumEntityUseAction;

public class NegativityPacketInListener implements Listeners {

	@EventListener(priority = EventPriority.PRE)
	public void onPacketReceive(PacketPreReceiveEvent e) {
		if (!e.hasPlayer() || e.getPacket().getPacketType() == null)
			return;
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p);
		PacketType type = packet.getPacketType();
		if (type == PacketType.Client.BLOCK_DIG && packet instanceof NPacketPlayInBlockDig) {
			NPacketPlayInBlockDig blockDig = (NPacketPlayInBlockDig) packet;
			if (blockDig.action != DigAction.FINISHED_DIGGING)
				return;

			Block b = blockDig.getBlock(p.getWorld());
			BlockBreakEvent event = new BlockBreakEvent(p, b);
			EventManager.callEvent(event);
			if (event.isCancelled())
				e.setCancelled(event.isCancelled());
		} else if (type == PacketType.Client.USE_ENTITY) {
			np.isAttacking = true;
			NPacketPlayInUseEntity useEntityPacket = (NPacketPlayInUseEntity) packet;
			if (useEntityPacket.action.equals(EnumEntityUseAction.ATTACK)) {
				p.getWorld().getEntityById(useEntityPacket.entityId).ifPresent(entity -> {
					PlayerDamageEntityEvent event = new PlayerDamageEntityEvent(p, entity, false);
					EventManager.callEvent(event);
					if (event.isCancelled())
						e.setCancelled(event.isCancelled());
				});
			}
		} else if (type.isFlyingPacket()) {
			NPacketPlayInFlying flying = (NPacketPlayInFlying) packet;
			if (np.cancelNextFlyingPacket) {
				np.cancelNextFlyingPacket = false;
				if (flying.hasPos) {
					p.setLocation(flying.getLocation(p.getWorld()));
				}
				np.lastDelta = np.delta;
				np.delta = new Location(p.getWorld(), 0, 0, 0, 0, 0);
				return;
			}
			np.addTick();
			if (flying.hasLocation()) {
				Location target = flying.getLocation(p.getWorld());
				Location from = p.getLocation();
				if (from == null) {
					from = target;
				}
				PlayerMoveEvent moveEvent = new PlayerMoveEvent(p, from, target);
				EventManager.callEvent(moveEvent);

				// This packet observer runs after forwarding the original packet.
				// Keep the internal location synchronized with the packet stream;
				// cancellation here cannot roll back vanilla movement.
				np.lastDelta = np.delta;
				np.delta = new Location(p.getWorld(),
						target.getX() - from.getX(), target.getY() - from.getY(), target.getZ() - from.getZ(),
						flying.hasLook ? target.getYaw() - from.getYaw() : np.lastDelta.getYaw(),
						flying.hasLook ? target.getPitch() - from.getPitch() : np.lastDelta.getPitch());
				p.setLocation(target);
			}
			if(flying.hasPos)
				np.downInvincibilityTicks();
		} else if (packet instanceof NPacketPlayInEntityAction) {
			NPacketPlayInEntityAction action = (NPacketPlayInEntityAction) packet;

			switch (action.action) {
			case LEAVE_BED:
			case OPEN_INVENTORY:
			case START_FALL_FLYING:
			case START_RIDING_JUMP:
			case STOP_RIDING_JUMP:
			case STOP_SLEEPING:
				break;
			case START_SNEAKING:
				PlayerToggleActionEvent sneakToggle = new PlayerToggleActionEvent(p, ToggleAction.SNEAK, false);
				EventManager.callEvent(sneakToggle);
				if(sneakToggle.isCancelled())
					e.setCancelled(true);
				break;
			case STOP_SNEAKING:
				break;
			case START_SPRINTING:
				PlayerToggleActionEvent sprintToggle = new PlayerToggleActionEvent(p, ToggleAction.SPRINT, false);
				EventManager.callEvent(sprintToggle);
				if(sprintToggle.isCancelled())
					e.setCancelled(true);
				break;
			case STOP_SPRINTING:
				break;
			}
		} else if (packet instanceof NPacketPlayInChat) {
			NPacketPlayInChat chat = (NPacketPlayInChat) packet;
			if (chat.message.startsWith("/")) {
				String cmd = chat.message.substring(1).split(" ")[0];
				String cmdArg = chat.message.substring(cmd.length() + 1); // +1 for the '/'
				if (cmdArg.startsWith(" "))
					cmdArg = cmdArg.substring(1);
				String[] arg = cmdArg.replace(" ", "").isEmpty() ? new String[0] : cmdArg.split(" ");
				String prefix = arg.length == 0 ? "" : arg[arg.length - 1].toLowerCase(Locale.ROOT);
				PlayerCommandPreProcessEvent preProcess = new PlayerCommandPreProcessEvent(p, cmd, arg, prefix, false);
				EventManager.callEvent(preProcess);
				if (preProcess.isCancelled())
					e.setCancelled(true);
			} else {
				PlayerChatEvent chatEvent = new PlayerChatEvent(p, chat.message);
				EventManager.callEvent(chatEvent);
				e.setCancelled(chatEvent.isCancelled());
			}
		}
	}
	
	@EventListener
	public void onEntityDismount(EntityDismountEvent e) {
		if(e.getEntity() instanceof Player) {
			NegativityPlayer np = NegativityPlayer.getNegativityPlayer((Player) e.getEntity());
			np.cancelNextFlyingPacket = true;
		}
	}
}
