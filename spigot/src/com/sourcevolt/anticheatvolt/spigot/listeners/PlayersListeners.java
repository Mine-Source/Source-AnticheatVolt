package com.sourcevolt.anticheatvolt.spigot.listeners;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerChangeWorldEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerConnectEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerDamagedByEntityEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerDamageEntityEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerToggleActionEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerToggleActionEvent.ToggleAction;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerCommandPreProcessEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerInteractEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerInteractEvent.Action;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerLeaveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerRegainHealthEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerTeleportEvent;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.spigot.SpigotNegativity;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotPlayer;
import com.sourcevolt.anticheatvolt.spigot.impl.item.SpigotItemStack;
import com.sourcevolt.anticheatvolt.spigot.impl.location.SpigotLocation;
import com.sourcevolt.anticheatvolt.spigot.impl.location.SpigotWorld;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.spigot.movement.PaperEntityReplication;
import com.sourcevolt.anticheatvolt.spigot.movement.PaperMovementPredictor;

public class PlayersListeners implements Listener {
	
	@EventHandler
	public void onQuit(PlayerQuitEvent e) {
		Player p = e.getPlayer();
		if(p.hasMetadata("NPC"))
			return;
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p.getUniqueId(), () -> new SpigotPlayer(p));
		// Stop packet/check processing immediately; cache removal remains
		// delayed briefly so the platform can finish its quit callbacks safely.
		np.setDisconnecting(true);
		PaperEntityReplication.record(p, p.getLocation(), true);
		np.movementHistory.clear();
		np.blockPlacementHistory.clear();
		np.movementCalibrationHistory.clear();
		np.violationLedger.clear();
		PlayerLeaveEvent event = new PlayerLeaveEvent(np.getPlayer(), np, e.getQuitMessage());
		EventManager.callEvent(event);
		e.setQuitMessage(event.getQuitMessage());
		Adapter.getAdapter().getScheduler().runDelayed(() -> NegativityPlayer.removeFromCache(p.getUniqueId(), np), 2);
	}
	
	@EventHandler
	public void onDamageByEntity(EntityDamageByEntityEvent e) {
		if (e.getEntity().hasMetadata("NPC")) {
			return;
		}
		if (e.getDamager() instanceof Player && !e.getDamager().hasMetadata("NPC")) {
			com.sourcevolt.anticheatvolt.api.entity.Player attacker =
					SpigotEntityManager.getPlayer((Player) e.getDamager());
			PlayerDamageEntityEvent attackEvent = new PlayerDamageEntityEvent(attacker,
					SpigotEntityManager.getEntity(e.getEntity()), false);
			EventManager.callEvent(attackEvent);
			if (attackEvent.isCancelled()) {
				e.setCancelled(true);
			}
		}
		if (e.getEntity() instanceof Player) {
			PlayerDamagedByEntityEvent damagedEvent = new PlayerDamagedByEntityEvent(
					SpigotEntityManager.getPlayer((Player) e.getEntity()),
					SpigotEntityManager.getEntity(e.getDamager()));
			EventManager.callEvent(damagedEvent);
			if (damagedEvent.isCancelled()) {
				e.setCancelled(true);
			}
		}
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerMove(org.bukkit.event.player.PlayerMoveEvent e) {
		if (e.getTo() == null || e instanceof org.bukkit.event.player.PlayerTeleportEvent
				|| e.getFrom().getWorld() != e.getTo().getWorld() || e.getPlayer().hasMetadata("NPC")
				|| (e.getFrom().getX() == e.getTo().getX()
				&& e.getFrom().getY() == e.getTo().getY()
				&& e.getFrom().getZ() == e.getTo().getZ())) {
			return;
		}
		NegativityPlayer np = NegativityPlayer.getCached(e.getPlayer().getUniqueId());
		if (np == null) {
			return;
		}
		if (np.isFreeze
				&& !e.getTo().getBlock().getRelative(org.bukkit.block.BlockFace.DOWN).getType().isAir()) {
			e.setCancelled(true);
			return;
		}
		// The native event runs before Paper applies the move, so custom
		// movement checks can now cancel or adjust the actual server movement.
		if (np.cancelNextFlyingPacket) {
			return;
		}
		com.sourcevolt.anticheatvolt.api.entity.Player wrapped = np.getPlayer();
		com.sourcevolt.anticheatvolt.api.location.Location from = new com.sourcevolt.anticheatvolt.api.location.Location(
				wrapped.getWorld(), e.getFrom().getX(), e.getFrom().getY(), e.getFrom().getZ(),
				e.getFrom().getYaw(), e.getFrom().getPitch());
		com.sourcevolt.anticheatvolt.api.location.Location to = new com.sourcevolt.anticheatvolt.api.location.Location(
				wrapped.getWorld(), e.getTo().getX(), e.getTo().getY(), e.getTo().getZ(),
				e.getTo().getYaw(), e.getTo().getPitch());
		np.lastDelta = np.delta;
		np.delta = new com.sourcevolt.anticheatvolt.api.location.Location(wrapped.getWorld(),
				to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ(),
				to.getYaw() - from.getYaw(), to.getPitch() - from.getPitch());
		np.nativeMovePreprocessed = true;
		np.addTick();
		np.nativeMoveTickPreIncremented = true;
		np.nativeMoveTickAtNanos = System.nanoTime();
		com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent event =
				new com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent(wrapped, from, to);
		EventManager.callEvent(event);
		if (event.isCancelled()) {
			e.setCancelled(true);
		} else if (event.hasToSet()) {
			com.sourcevolt.anticheatvolt.api.location.Location destination = event.getTo();
			if (destination == null || destination.getWorld() == null
					|| !destination.getWorld().equals(from.getWorld())
					|| !Double.isFinite(destination.getX()) || !Double.isFinite(destination.getY())
					|| !Double.isFinite(destination.getZ())) {
				e.setCancelled(true);
				return;
			}
			e.setTo(SpigotLocation.fromCommon(destination));
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void captureNativeMoveOutcome(org.bukkit.event.player.PlayerMoveEvent e) {
		if (e.getTo() == null || e instanceof org.bukkit.event.player.PlayerTeleportEvent
				|| e.getPlayer().hasMetadata("NPC")) {
			return;
		}
		NegativityPlayer np = NegativityPlayer.getCached(e.getPlayer().getUniqueId());
		if (np == null || (!np.nativeMovePreprocessed
				&& e.getFrom().getX() == e.getTo().getX()
				&& e.getFrom().getY() == e.getTo().getY()
				&& e.getFrom().getZ() == e.getTo().getZ())) {
			return;
		}
		com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(e.getPlayer());
		com.sourcevolt.anticheatvolt.api.location.Location from = new com.sourcevolt.anticheatvolt.api.location.Location(
				wrapped.getWorld(), e.getFrom().getX(), e.getFrom().getY(), e.getFrom().getZ(),
				e.getFrom().getYaw(), e.getFrom().getPitch());
		com.sourcevolt.anticheatvolt.api.location.Location to = new com.sourcevolt.anticheatvolt.api.location.Location(
				wrapped.getWorld(), e.getTo().getX(), e.getTo().getY(), e.getTo().getZ(),
				e.getTo().getYaw(), e.getTo().getPitch());
		np.nativeMoveFrom = from;
		np.nativeMoveTo = to;
		np.nativeMoveCancelled = e.isCancelled();
		np.nativeMoveAtNanos = System.nanoTime();
		if (!np.nativeMovePreprocessed) {
			np.lastDelta = np.delta;
			np.addTick();
		}
		np.nativeMovePreprocessed = false;
		com.sourcevolt.anticheatvolt.api.location.Location accepted = e.isCancelled() ? from : to;
		if (e.isCancelled()) {
			np.delta = new com.sourcevolt.anticheatvolt.api.location.Location(wrapped.getWorld(), 0, 0, 0, 0, 0);
		} else {
			np.delta = new com.sourcevolt.anticheatvolt.api.location.Location(wrapped.getWorld(),
					to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ(),
					to.getYaw() - from.getYaw(), to.getPitch() - from.getPitch());
			wrapped.setLocation(new com.sourcevolt.anticheatvolt.api.location.Location(wrapped.getWorld(),
					to.getX(), to.getY(), to.getZ(), to.getYaw(), to.getPitch()));
		}
		PaperEntityReplication.record(e.getPlayer(), accepted == from ? e.getFrom() : e.getTo(), false);
		np.movementHistory.add(new com.sourcevolt.anticheatvolt.api.movement.MovementHistory.Frame(
				np.getTicks(), System.nanoTime(), accepted.getWorld().getName(),
					accepted.getX(), accepted.getY(), accepted.getZ(),
					np.delta.getX(), np.delta.getY(), np.delta.getZ(),
					accepted.getYaw(), accepted.getPitch(), e.getPlayer().isOnGround(), e.isCancelled(),
				e.getPlayer().getEyeLocation().getY() - e.getPlayer().getLocation().getY()));
		if (!e.isCancelled() && !(e instanceof org.bukkit.event.player.PlayerTeleportEvent)
				&& Adapter.getAdapter().getConfig().getBoolean("movement.prediction.shadow.enabled", false)) {
			if (e.getTo() != null) PaperMovementPredictor.sample(e.getPlayer(), e.getFrom(), e.getTo(), np);
		}
	}

	@EventHandler
	public void onToggleSneak(PlayerToggleSneakEvent e) {
		PlayerToggleActionEvent event = new PlayerToggleActionEvent(
				SpigotEntityManager.getPlayer(e.getPlayer()), ToggleAction.SNEAK, false);
		EventManager.callEvent(event);
		if (event.isCancelled()) {
			e.setCancelled(true);
		}
	}

	@EventHandler
	public void onToggleSprint(PlayerToggleSprintEvent e) {
		PlayerToggleActionEvent event = new PlayerToggleActionEvent(
				SpigotEntityManager.getPlayer(e.getPlayer()), ToggleAction.SPRINT, false);
		EventManager.callEvent(event);
		if (event.isCancelled()) {
			e.setCancelled(true);
		}
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onAsyncChat(AsyncPlayerChatEvent e) {
		if (e.getPlayer().hasMetadata("NPC")) {
			return;
		}
		String originalMessage = e.getMessage();
		com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent event;
		if (e.isAsynchronous()) {
			try {
				event = Bukkit.getScheduler().callSyncMethod(SpigotNegativity.getInstance(), () -> {
					com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent syncEvent =
							new com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent(
									SpigotEntityManager.getPlayer(e.getPlayer()), originalMessage);
					EventManager.callEvent(syncEvent);
					return syncEvent;
				}).get();
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return;
			} catch (ExecutionException failure) {
				SpigotNegativity.getInstance().getLogger().log(Level.SEVERE,
						"Could not process chat on the server thread", failure.getCause());
				return;
			}
		} else {
			event = new com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent(
					SpigotEntityManager.getPlayer(e.getPlayer()), originalMessage);
			EventManager.callEvent(event);
		}

		if (event.isCancelled() || event.getMessage() == null) {
			e.setCancelled(true);
		} else if (!event.getMessage().equals(e.getMessage())) {
			e.setMessage(event.getMessage());
		}
	}

	@EventHandler
	public void onCommandPreProcess(PlayerCommandPreprocessEvent e) {
		String message = e.getMessage();
		if (message == null || !message.startsWith("/")) {
			return;
		}
		String commandLine = message.substring(1).trim();
		if (commandLine.isEmpty()) {
			return;
		}
		String[] parts = commandLine.split("\\s+");
		String[] arguments = java.util.Arrays.copyOfRange(parts, 1, parts.length);
		String prefix = arguments.length == 0 ? "" : arguments[arguments.length - 1].toLowerCase(java.util.Locale.ROOT);
		PlayerCommandPreProcessEvent event = new PlayerCommandPreProcessEvent(
				SpigotEntityManager.getPlayer(e.getPlayer()), parts[0], arguments, prefix, false);
		EventManager.callEvent(event);
		if (event.isCancelled()) {
			e.setCancelled(true);
		}
	}
	
	@EventHandler
	public void onDeath(PlayerDeathEvent e) {
		if(e.getEntity().hasMetadata("NPC"))
			return;
		EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.player.PlayerDeathEvent(SpigotEntityManager.getPlayer(e.getEntity())));
	}
	
	@EventHandler
	public void onInteract(org.bukkit.event.player.PlayerInteractEvent e) {
		PlayerInteractEvent event = new PlayerInteractEvent(SpigotEntityManager.getPlayer(e.getPlayer()), Action.valueOf(e.getAction().name()));
		EventManager.callEvent(event);
		if(event.isCancelled())
			e.setCancelled(event.isCancelled());
	}
	
	@EventHandler
	public void onChangeWorld(PlayerChangedWorldEvent e) {
		NegativityPlayer state = NegativityPlayer.getCached(e.getPlayer().getUniqueId());
		if (state != null) {
			state.movementHistory.clear();
			state.blockPlacementHistory.clear();
			state.movementCalibrationHistory.clear();
			if (state.getPlayer().getWorld() != null) state.getPlayer().getWorld().clearBlockHistory();
		}
		org.bukkit.World old = e.getPlayer().getWorld();
		EventManager.callEvent(new PlayerChangeWorldEvent(SpigotEntityManager.getPlayer(e.getPlayer()), World.getWorld(old.getName(), (a) -> new SpigotWorld(old))));
	}
	
	@EventHandler
	public void onItemConsume(PlayerItemConsumeEvent e) {
		com.sourcevolt.anticheatvolt.api.events.player.PlayerItemConsumeEvent event =
				new com.sourcevolt.anticheatvolt.api.events.player.PlayerItemConsumeEvent(
						SpigotEntityManager.getPlayer(e.getPlayer()), new SpigotItemStack(e.getItem()));
		EventManager.callEvent(event);
		if (event.isCancelled()) {
			e.setCancelled(true);
		}
	}
	
	@EventHandler
	public void onRegainHealth(EntityRegainHealthEvent e) {
		if(e.getEntity() instanceof Player && !e.getEntity().hasMetadata("NPC") && (e.getRegainReason().equals(RegainReason.EATING) || e.getRegainReason().equals(RegainReason.SATIATED))) {
			PlayerRegainHealthEvent event = new PlayerRegainHealthEvent(SpigotEntityManager.getPlayer((Player) e.getEntity()));
			EventManager.callEvent(event);
			if(event.isCancelled())
				e.setCancelled(event.isCancelled());
		}
	}
	
	@EventHandler(priority = EventPriority.HIGHEST)
	public void onPreLogin(AsyncPlayerPreLoginEvent e) {
		LoginEvent event = new LoginEvent(e.getUniqueId(), e.getName(), Result.valueOf(e.getLoginResult().name()), e.getAddress(), e.getKickMessage());
		EventManager.callEvent(event);
		e.setKickMessage(event.getKickMessage());
		e.setLoginResult(AsyncPlayerPreLoginEvent.Result.valueOf(event.getLoginResult().name()));
	}
	
	@EventHandler
	public void onTeleport(org.bukkit.event.player.PlayerTeleportEvent e) {
		if(e.getPlayer().hasMetadata("NPC"))
			return;
		if (e.getFrom() != null) PaperEntityReplication.record(e.getPlayer(), e.getFrom(), true);
		if (e.getTo() != null) PaperEntityReplication.record(e.getPlayer(), e.getTo(), false);
		NegativityPlayer state = NegativityPlayer.getCached(e.getPlayer().getUniqueId());
		if (state != null) {
			state.movementHistory.clear();
			state.blockPlacementHistory.clear();
			if (state.getPlayer().getWorld() != null) state.getPlayer().getWorld().clearBlockHistory();
		}
		com.sourcevolt.anticheatvolt.api.entity.Player p = SpigotEntityManager.getPlayer(e.getPlayer());
		EventManager.callEvent(new PlayerTeleportEvent(p, SpigotLocation.toCommon(e.getFrom(), p), SpigotLocation.toCommon(e.getTo(), p)));
	}
	
	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void captureTeleportMovementBaseline(org.bukkit.event.player.PlayerTeleportEvent e) {
		if (e.getPlayer().hasMetadata("NPC") || e.getTo() == null || e.getTo().getWorld() == null) return;
		NegativityPlayer state = NegativityPlayer.getCached(e.getPlayer().getUniqueId());
		if (state != null) recordMovementBaseline(e.getPlayer(), state, e.getTo());
	}

	private static void recordMovementBaseline(Player player, NegativityPlayer state, org.bukkit.Location location) {
		if (player == null || state == null || location == null || location.getWorld() == null) return;
		state.movementHistory.add(new com.sourcevolt.anticheatvolt.api.movement.MovementHistory.Frame(
				state.getTicks(), System.nanoTime(), location.getWorld().getName(),
					location.getX(), location.getY(), location.getZ(), 0.0D, 0.0D, 0.0D,
					location.getYaw(), location.getPitch(), player.isOnGround(), false, player.getEyeHeight()));
	}

	@EventHandler
	public void onPlayerDeath(PlayerDeathEvent e) {
		if (!e.getEntity().hasMetadata("NPC")) {
			PaperEntityReplication.record(e.getEntity(), e.getEntity().getLocation(), true);
		}
	}

	@EventHandler
	public void onPlayerJoin(PlayerJoinEvent e) {
		Player p = e.getPlayer();
		if(p.hasMetadata("NPC"))
			return;
		NegativityPlayer cached = NegativityPlayer.getCached(p.getUniqueId());
		if (cached != null && cached.isDisconnecting()) {
			// A reconnect can happen before the previous quit's delayed cleanup.
			// Retire only that old instance before creating state for this session.
			NegativityPlayer.removeFromCache(p.getUniqueId(), cached);
		}
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p.getUniqueId(), () -> new SpigotPlayer(p));
		recordMovementBaseline(p, np, p.getLocation());
		PlayerConnectEvent event = new PlayerConnectEvent(np.getPlayer(), np, e.getJoinMessage());
		EventManager.callEvent(event);
		e.setJoinMessage(event.getJoinMessage());
	}
}
