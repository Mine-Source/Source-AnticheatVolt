package com.sourcevolt.anticheatvolt.common.server;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketPreReceiveEvent;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity;

/**
 * Updates the anticheat's packet-derived player state.
 *
 * <p>Gameplay cancellation is handled by the native Paper event bridges. This
 * listener observes packets only after they have been forwarded to the server.</p>
 */
public class VoltPacketInListener implements Listeners {

	@EventListener
	public void onPacketReceive(PacketPreReceiveEvent e) {
		if (!e.hasPlayer() || e.getPacket().getPacketType() == null) {
			return;
		}
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		VoltPlayer np = VoltPlayer.getVoltPlayer(p);
		PacketType type = packet.getPacketType();

		if (type == PacketType.Client.USE_ENTITY
				&& packet instanceof NPacketPlayInUseEntity
				&& ((NPacketPlayInUseEntity) packet).action == NPacketPlayInUseEntity.EnumEntityUseAction.ATTACK) {
			np.markAttacking();
		}

		if (type.isFlyingPacket() && packet instanceof NPacketPlayInFlying) {
			NPacketPlayInFlying flying = (NPacketPlayInFlying) packet;
			if (np.cancelNextFlyingPacket) {
				np.cancelNextFlyingPacket = false;
				long outcomeAge = System.nanoTime() - np.nativeMoveAtNanos;
				boolean hasFreshOutcome = np.nativeMoveAtNanos != 0L
						&& outcomeAge >= 0L && outcomeAge <= 250_000_000L
						&& np.nativeMoveFrom != null && np.nativeMoveTo != null;
				if (flying.hasPos && !hasFreshOutcome) {
					p.setLocation(flying.getLocation(p.getWorld()));
				}
				np.nativeMoveFrom = null;
				np.nativeMoveTo = null;
				np.nativeMoveCancelled = false;
				np.nativeMoveAtNanos = 0L;
				np.nativeMoveTickPreIncremented = false;
				np.nativeMoveTickAtNanos = 0L;
				np.lastDelta = np.delta;
				np.delta = new Location(p.getWorld(), 0, 0, 0, 0, 0);
				return;
			}

			long tickAge = System.nanoTime() - np.nativeMoveTickAtNanos;
			boolean tickAlreadyAdvanced = np.nativeMoveTickPreIncremented
					&& tickAge >= 0L && tickAge <= 100_000_000L;
			np.nativeMoveTickPreIncremented = false;
			np.nativeMoveTickAtNanos = 0L;
			if (!tickAlreadyAdvanced) {
				np.addTick();
			}
			if (flying.hasLocation()) {
				long nativeOutcomeAge = System.nanoTime() - np.nativeMoveAtNanos;
				boolean hasNativeOutcome = np.nativeMoveAtNanos != 0L
						&& nativeOutcomeAge >= 0L && nativeOutcomeAge <= 250_000_000L
						&& np.nativeMoveFrom != null && np.nativeMoveTo != null;
				boolean nativeMoveCancelled = hasNativeOutcome && np.nativeMoveCancelled;
				Location from;
				Location target;
				if (hasNativeOutcome) {
					Location nativeFrom = np.nativeMoveFrom;
					Location nativeTo = np.nativeMoveTo;
					from = new Location(p.getWorld(), nativeFrom.getX(), nativeFrom.getY(), nativeFrom.getZ(),
							nativeFrom.getYaw(), nativeFrom.getPitch());
					target = new Location(p.getWorld(), nativeTo.getX(), nativeTo.getY(), nativeTo.getZ(),
							nativeTo.getYaw(), nativeTo.getPitch());
				} else {
					target = flying.getLocation(p.getWorld());
					from = p.getLocation();
					if (from == null) {
						from = target;
					}
				}

				// Consume the native outcome once; a later packet must not reuse it.
				np.nativeMoveFrom = null;
				np.nativeMoveTo = null;
				np.nativeMoveCancelled = false;
				np.nativeMoveAtNanos = 0L;

				boolean blockedByFreeze = !hasNativeOutcome && np.isFreeze
						&& !target.clone().sub(0, 1, 0).getBlock().getType().equals(Materials.AIR);
				if (nativeMoveCancelled) {
					// The monitor-stage native bridge already reset delta and preserved lastDelta.
				} else if (blockedByFreeze) {
					np.lastDelta = np.delta;
					np.delta = new Location(p.getWorld(), 0, 0, 0, 0, 0);
				} else if (!hasNativeOutcome) {
					np.lastDelta = np.delta;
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
		}
	}

	@EventListener
	public void onEntityDismount(com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent e) {
		if (e.getEntity() instanceof Player) {
			VoltPlayer np = VoltPlayer.getVoltPlayer((Player) e.getEntity());
			np.cancelNextFlyingPacket = true;
		}
	}
}
