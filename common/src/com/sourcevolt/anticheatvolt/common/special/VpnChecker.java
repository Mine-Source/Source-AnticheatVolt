package com.sourcevolt.anticheatvolt.common.special;

import java.util.HashMap;
import java.util.Map.Entry;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.json.JSONObject;
import com.sourcevolt.anticheatvolt.api.json.parser.JSONParser;
import com.sourcevolt.anticheatvolt.api.json.parser.ParseException;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;
import com.sourcevolt.anticheatvolt.universal.utils.IpAddressMatcher;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class VpnChecker extends Special implements Listeners {

	private final HashMap<IpAddressMatcher, VpnResult> subnets = new HashMap<>();

	public VpnChecker() {
		super(SpecialKeys.VPN_CHECKER, Materials.EYE_OF_ENDER);
	}

	@EventListener
	public void onLogin(LoginEvent e) {
		if (!e.getLoginResult().equals(Result.ALLOWED) || !isActive()) // already kicked
			return;
		if (e.getAddress() == null || e.getAddress().getHostAddress() == null) // no IP to use
			return;
		String ip = e.getAddress().getHostAddress();
		for (Entry<IpAddressMatcher, VpnResult> entries : new HashMap<>(subnets).entrySet()) {
			if (entries.getKey().matches(ip)) {
				manageVpn(e, ip, entries.getValue());
				return;
			}
		}
		UniversalUtils.getContentFromURL("https://api.negativity.fr/ip/" + ip).ifPresent(result -> {
			if(result == null)
				return; // prevent wrong result from API
			try {
				JSONObject json = (JSONObject) new JSONParser().parse(result);
				if(json.getOrDefault("status", "200").toString().equalsIgnoreCase("500")) // can't load this
					return;
				VpnResult vpn = new VpnResult(json);
				subnets.put(vpn.getMatcher(), vpn);
				manageVpn(e, ip, vpn);
			} catch (ParseException e1) {
				e1.printStackTrace();
			}
		});
	}

	private void manageVpn(LoginEvent e, String ip, VpnResult result) {
		boolean shouldKick = false, shouldBan = false;
		if (result.isVPN()) {
			shouldKick = getConfig().getBoolean("vpn.kick", true);
			shouldBan = getConfig().getBoolean("vpn.ban", false);
		}
		if (result.isProxy()) {
			shouldKick = getConfig().getBoolean("proxy.kick", true) || shouldKick;
			shouldBan = getConfig().getBoolean("proxy.ban", false) || shouldBan;
		}
		String reason = getConfig().getString("message-reason");
		if (shouldBan) {
			String banTime = getConfig().getString("vpn.time");
			BanManager.executeBan(Ban.active(e.getUUID(), reason, "Source AnticheatVolt", SanctionnerType.CONSOLE, banTime == null || banTime.isBlank() ? -1 : Integer.parseInt(banTime.trim()) * 1000, "VPN/Proxy", ip));
		} else if (shouldKick) {
			e.setKickMessage(reason);
			e.setLoginResult(Result.KICK_OTHER);
			Player cible = Adapter.getAdapter().getPlayer(e.getUUID());
			if (cible != null)
				cible.kick(reason);
		}
	}

	public class VpnResult {

		private final boolean proxy, vpn, hosting;
		private final String ip, code, name;

		public VpnResult(JSONObject data) {
			this.proxy = UniversalUtils.getBoolean(data.get("proxy"));
			this.hosting = UniversalUtils.getBoolean(data.get("hosting"));
			this.vpn = UniversalUtils.getBoolean(data.get("vpn"));

			this.ip = data.get("ip").toString();
			this.code = data.get("code").toString();
			this.name = data.get("name").toString();
		}

		/**
		 * WARN: This is not safe yet and can have false flag (mostly some known as
		 * false but really are. Opposite never happen.
		 * 
		 * @return true if it's hosting
		 */
		public boolean isHosting() {
			return hosting;
		}

		public boolean isProxy() {
			return proxy;
		}

		public boolean isVPN() {
			return vpn;
		}

		public String getIp() {
			return ip;
		}

		public String getCode() {
			return code;
		}

		public String getName() {
			return name;
		}
		
		public IpAddressMatcher getMatcher() {
			return new IpAddressMatcher(ip);
		}
	}
}
