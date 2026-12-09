package com.sourcevolt.anticheatvolt.common;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryCloseEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerConnectEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerLeaveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerTeleportEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory.NegativityInventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryType;
import com.sourcevolt.anticheatvolt.common.commands.ReportCommand;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.GlobalPlayerInventory;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccount;
import com.sourcevolt.anticheatvolt.universal.ban.AltAccountBan;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.ban.BanStatus;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;
import com.sourcevolt.anticheatvolt.universal.storage.account.NegativityAccountStorage;
import com.sourcevolt.anticheatvolt.universal.utils.ChatUtils;
import com.sourcevolt.anticheatvolt.universal.utils.SemVer;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.universal.webhooks.WebhookManager;

public class ConnectionManager implements Listeners {

	@EventListener
	public void onConnect(PlayerConnectEvent e) {
		Player p = e.getPlayer();
		NegativityPlayer np = e.getNegativityPlayer();
		Adapter ada = Adapter.getAdapter();
		if (!ada.getPlatformID().isProxy())
			np.delta = np.lastDelta = p.getLocation().clone();
		np.addInvincibilityTicks(5, "Connection");
		ada.debug(Debug.GENERAL,
				"Player " + p.getName() + " just connect using protocol " + p.getProtocolVersion() + " (version: " + p.getPlayerVersion().getName() + "). EntityId: " + p.getEntityId());
		if (UniversalUtils.isMe(p.getUniqueId()))
			p.sendMessage(ChatColor.GREEN + "Ce serveur utilise Negativity ! Waw :')");

		String ip = p.getIP();
		List<Ban> banOnIP = BanManager.getActiveBanOnSameIP(ip);
		if (banOnIP != null && !banOnIP.isEmpty()) {
			List<NegativityAccount> accounts = new ArrayList<>();
			banOnIP.forEach((ban) -> accounts.add(NegativityAccount.get(ban.getPlayerId())));

			long warns = accounts.stream().mapToLong(NegativityAccount::countAllWarns).sum();

			AltAccountBan alt = BanManager.getAltBanFor(banOnIP.size() + 1);
			if (alt != null && alt.hasCondition(warns, warns)) {
				String reason = alt.getAlertMessage() == null ? "Alt unauthorized" : alt.getAlertMessage();
				switch (alt.getAction()) {
				case ALERT:
					p.sendMessage(alt.getAlertMessage());
					break;
				case ALERT_MOD:
					ada.getOnlinePlayers().stream().filter((mod) -> Perm.hasPerm(mod, Perm.SHOW_ALERT))
							.forEach((mod) -> mod.sendMessage(alt.getAlertMessage().replaceAll("%name%", p.getName())));
					break;
				case BAN:
					BanManager.executeBan(new Ban(p.getUniqueId(), reason, "Negativity", SanctionnerType.PLUGIN, alt.isBanDef() ? -1 : alt.getBanTime(), "Alt", ip, BanStatus.ACTIVE));
					break;
				case BAN_ALL:
					long time = alt.isBanDef() ? -1 : alt.getBanTime();
					for (UUID allPlayers : NegativityAccountStorage.getStorage().getPlayersOnIP(ip)) {
						BanManager.executeBan(new Ban(allPlayers, reason, "Negativity", SanctionnerType.PLUGIN, time, "Alt", ip, BanStatus.ACTIVE));
					}
					break;
				}
			}
		}

		if (Perm.hasPerm(np, Perm.SHOW_REPORT)) {
			if (ReportCommand.REPORT_LAST.size() > 0) {
				for (String msg : ReportCommand.REPORT_LAST)
					p.sendMessage(msg);
				ReportCommand.REPORT_LAST.clear();
			}

			if (Perm.hasPerm(np, Perm.SHOW_ALERT)) {
				CompletableFuture.runAsync(() -> {
					SemVer latestVersion = UniversalUtils.getLatestVersionIfNewer();
					if (latestVersion != null) {
						ada.sendMessageRunnableHover(p, Messages.getMessage(p, "messages_update.new.message", "%version%", latestVersion.toFormattedString()),
								Messages.getMessage(p, "messages_update.new.hover"), "https://www.spigotmc.org/resources/86874/");
					}
				});
			}
		}
	}

	@EventListener
	public void onLogin(LoginEvent e) {
		NegativityPlayer.removeFromCache(e.getUUID()); // remove all possible old things
		if (!BanManager.shouldNegativityHandleBans() || !e.getLoginResult().equals(Result.ALLOWED) || !BanManager.banActive) // already kicked or ban not enabled
			return;
		UUID playerId = e.getUUID();

		NegativityAccount account = NegativityAccount.get(playerId);

		Adapter ada = Adapter.getAdapter();
		Ban activeBan = BanManager.getActiveBan(playerId);
		if (activeBan != null) {
			String kickMsgKey;
			String formattedExpiration;
			if (activeBan.isDefinitive()) {
				kickMsgKey = "ban.kick_def";
				formattedExpiration = "definitively";
			} else {
				kickMsgKey = "ban.kick_time";
				formattedExpiration = ChatUtils.formatTime(activeBan.getExpirationTime());
			}
			e.setLoginResult(Result.KICK_BANNED);
			e.setKickMessage(Messages.getMessage(account, kickMsgKey, "%reason%", activeBan.getReason(), "%time%", formattedExpiration, "%by%", activeBan.getBannedBy()));
			ada.getAccountManager().dispose(playerId);
		}
	}

	@EventListener
	public void onTeleport(PlayerTeleportEvent e) {
		Player p = e.getPlayer();
		if(e.getFrom().distance(e.getTo()) > 200) // should reload chunks
			NegativityPlayer.getNegativityPlayer(p).addInvincibilityTicks(3, "Teleportation");
	}

	@EventListener
	public void onLeft(PlayerLeaveEvent e) {
		Player p = e.getPlayer();
		WebhookManager.getWebhooks().forEach(w -> w.clean(p));
		GlobalPlayerInventory.PLAYER_SEE_PLAYER_INV.remove(p.getUniqueId());
	}
	
	@EventListener
	public void onInventoryClose(InventoryCloseEvent e) {
		Player p = e.getPlayer();
		if(e.getInventory().getType().equals(InventoryType.PLAYER)) {
			Player cible = GlobalPlayerInventory.PLAYER_SEE_PLAYER_INV.get(p.getUniqueId());
			if(cible == null)
				return;
			InventoryManager.open(NegativityInventory.GLOBAL_PLAYER, p, cible);
		}
	}
}
