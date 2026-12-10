package com.sourcevolt.anticheatvolt.common.server;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.channel.ProxyChannelNegativityMessageEvent;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccount;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.AccountUpdateMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.AlertMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.PlayerVersionMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyExecuteBanMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyExecuteWarnMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyPingMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyConnectMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyRevokeBanMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ReportMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ShowAlertStatusMessage;
import com.sourcevolt.anticheatvolt.universal.warn.WarnManager;

public class ProxyEventsManager implements Listeners {

	/**
	 * Maximum number of proxy reports retained while no moderator is available.
	 * Keeping only the newest reports prevents an authenticated but noisy
	 * backend from growing this process-wide queue without bound.
	 */
	public static final int MAX_PENDING_REPORTS = 1_000;
	public static final List<ReportMessage> REPORTS = new ArrayList<>();

	private static void enqueuePendingReport(ReportMessage report) {
		synchronized (REPORTS) {
			if (REPORTS.size() >= MAX_PENDING_REPORTS) {
				REPORTS.remove(0);
			}
			REPORTS.add(report);
		}
	}

	@EventListener
	public void onChannelMessage(ProxyChannelNegativityMessageEvent e) {
		Player p = e.getPlayer();
		NegativityMessage message = e.getMessage();
		Adapter ada = Adapter.getAdapter();
		if (message == null) {
			ada.getLogger().warn("Ignored proxy plugin event without a decoded message.");
			return;
		}
		if (message instanceof AlertMessage) {
			AlertMessage alert = (AlertMessage) message;
			Player cible = ada.getPlayer(alert.getPlayerUUID());
			if (cible == null) {
				ada.debug(Debug.BEHAVIOR, "Ignored alert for a player who is no longer connected.");
				return;
			}
			String playername = cible.getName();
			String serverName = cible.getServerName();
			Object[] place = new Object[] { "%name%", playername, "%cheat%", alert.getCheat(), "%server_name%",
					serverName, "%reliability%", alert.getReliability(), "%ping%", alert.getPing(), "%nb%",
					alert.getAlertsCount() };
			String alertMessageKey = alert.isMultiple() ? "alert_multiple" : "alert";
			for (Player mod : ada.getOnlinePlayers()) {
				NegativityPlayer nPlayer = NegativityPlayer.getNegativityPlayer(mod);
				if (Perm.hasPerm(mod, Perm.SHOW_ALERT) && nPlayer.getAccount().isShowAlert()) {
					String msg = Messages.getMessage(mod, alertMessageKey, place);
					String hover = Messages.getMessage(mod, "alert_hover", place);
					Cheat.CheatHover hoverInfo = alert.getHoverInfo();
					if (hoverInfo != null) {
						hover += "\n\n";
						hover += Messages.getMessage(hoverInfo.compile(nPlayer));
					}
					hover += "\n\n";
					hover += Messages.getMessage(mod, "alert_tp_info", "%playername%", playername);
					ada.sendMessageRunnableHover(mod, msg, hover, "/negativitytp " + p.getName());
				}
			}
		} else if (message instanceof ReportMessage) {
			ReportMessage report = (ReportMessage) message;
			Object[] place = new Object[] { "%name%", report.getReported(), "%reason%", report.getReason(), "%report%",
					report.getReporter() };
			boolean hasPermitted = false;
			for (Player mod : ada.getOnlinePlayers()) {
				if (Perm.hasPerm(mod, Perm.SHOW_REPORT)) {
					hasPermitted = true;
					ada.sendMessageRunnableHover(mod, Messages.getMessage(mod, "report", place),
							Messages.getMessage(mod, "report_hover", "%playername%", report.getReported()), "/negativitytp " + p.getName());
				}
			}
			if (!hasPermitted)
				enqueuePendingReport(report);
		} else if (message instanceof ProxyExecuteWarnMessage) {
			ProxyExecuteWarnMessage warnMessage = (ProxyExecuteWarnMessage) message;
			WarnManager.executeWarn(warnMessage.getWarn());
		} else if (message instanceof ProxyExecuteBanMessage) {
			ProxyExecuteBanMessage banMessage = (ProxyExecuteBanMessage) message;
			BanManager.executeBan(banMessage.getBan());
		} else if (message instanceof ProxyRevokeBanMessage) {
			ProxyRevokeBanMessage revocationMessage = (ProxyRevokeBanMessage) message;
			BanManager.revokeBan(revocationMessage.getPlayerId());
		} else if (message instanceof AccountUpdateMessage) {
			AccountUpdateMessage accountUpdateMessage = (AccountUpdateMessage) message;
			ada.getAccountManager().update(accountUpdateMessage.getAccount());
		} else if (message instanceof PlayerVersionMessage) {
			p.sendPluginMessage(NegativityMessagesManager.CHANNEL_ID,
					new PlayerVersionMessage(p.getUniqueId(), Version.getVersionByProtocolID(p.getProtocolVersion())));
		} else if (message instanceof ShowAlertStatusMessage) {
			ShowAlertStatusMessage msg = (ShowAlertStatusMessage) message;
			NegativityAccount.get(msg.getUUID()).setShowAlert(msg.isShowAlert());
		} else if (message instanceof ProxyPingMessage) {
			Adapter.getAdapter().debug(Debug.GENERAL, "Received proxy ping from " + p.getName() + ": " + p.getServerName());
			p.sendPluginMessage(NegativityMessagesManager.CHANNEL_ID,
					new ProxyPingMessage(NegativityMessagesManager.PROTOCOL_VERSION, ada.getAllPlugins()));
		} else if (message instanceof ProxyConnectMessage) {
			p.sendToServer(((ProxyConnectMessage) message).getServerName());
		} else
			ada.getLogger().warn("Unhandled plugin message: " + message.getClass().getName());
	}
}
