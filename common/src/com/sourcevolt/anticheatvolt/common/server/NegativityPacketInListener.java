package com.sourcevolt.anticheatvolt.common.server;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketPreReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInChat;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;

/**
 * Updates the anticheat's packet-derived player state.
 *
 * <p>Gameplay cancellation is handled by the native Paper event bridges. This
 * listener observes packets only after they have been forwarded to the server.</p>
 */
public class NegativityPacketInListener implements Listeners {

	@EventListener
	public void onPacketReceive(PacketPreReceiveEvent e) {
		if (!e.hasPlayer() || e.getPacket().getPacketType() == null) {
			return;
		}
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p);
		PacketType type = packet.getPacketType();

		if (type == PacketType.Client.USE_ENTITY) {
			np.isAttacking = true;
		}

		if (type.isFlyingPacket()) {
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

				boolean hasNativeOutcome = samePosition(from, np.nativeMoveFrom);
				boolean nativeMoveCancelled = hasNativeOutcome && np.nativeMoveCancelled;
				if (hasNativeOutcome && !nativeMoveCancelled && np.nativeMoveTo != null) {
					Location nativeTarget = np.nativeMoveTo;
					target = new Location(p.getWorld(), nativeTarget.getX(), nativeTarget.getY(), nativeTarget.getZ(),
							nativeTarget.getYaw(), nativeTarget.getPitch());
				}
				// Consume the native outcome once; a later packet must not reuse it.
				np.nativeMoveFrom = null;
				np.nativeMoveTo = null;
				np.nativeMoveCancelled = false;

				boolean blockedByFreeze = np.isFreeze
						&& !target.clone().sub(0, 1, 0).getBlock().getType().equals(Materials.AIR);
				np.lastDelta = np.delta;
				if (nativeMoveCancelled || blockedByFreeze) {
					np.delta = new Location(p.getWorld(), 0, 0, 0, 0, 0);
				} else {
					EventManager.callEvent(new PlayerMoveEvent(p, from, target));
					np.delta = new Location(p.getWorld(),
							target.getX() - from.getX(), target.getY() - from.getY(), target.getZ() - from.getZ(),
							flying.hasLook ? target.getYaw() - from.getYaw() : np.lastDelta.getYaw(),
							flying.hasLook ? target.getPitch() - from.getPitch() : np.lastDelta.getPitch());
					p.setLocation(target);
				}
			}
			if (flying.hasPos) {
				np.downInvincibilityTicks();
			}
		} else if (packet instanceof NPacketPlayInChat) {
			NPacketPlayInChat chat = (NPacketPlayInChat) packet;
			if (!chat.message.startsWith("/")) {
				// Chat packet observers run after forwarding. Cancellation must be
				// implemented by a native chat event, not this notification.
				EventManager.callEvent(new PlayerChatEvent(p, chat.message));
			}
		}
	}

	private static boolean samePosition(Location first, Location second) {
		if (first == null || second == null || first.getWorld() == null || second.getWorld() == null
				|| !first.getWorld().equals(second.getWorld())) {
			return false;
		}
		return Math.abs(first.getX() - second.getX()) < 1.0E-6D
				&& Math.abs(first.getY() - second.getY()) < 1.0E-6D
				&& Math.abs(first.getZ() - second.getZ()) < 1.0E-6D;
	}

	@EventListener
	public void onEntityDismount(com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent e) {
		if (e.getEntity() instanceof Player) {
			NegativityPlayer np = NegativityPlayer.getNegativityPlayer((Player) e.getEntity());
			np.cancelNextFlyingPacket = true;
		}
	}
}
