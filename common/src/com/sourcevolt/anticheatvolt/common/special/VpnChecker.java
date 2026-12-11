package com.sourcevolt.anticheatvolt.common.special;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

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

	private static final long CACHE_TTL_MILLIS = TimeUnit.HOURS.toMillis(6);
	private static final int MAX_RESPONSE_CHARS = 16_384;
	private final ConcurrentHashMap<IpAddressMatcher, VpnResult> subnets = new ConcurrentHashMap<>();

	public VpnChecker() {
		super(SpecialKeys.VPN_CHECKER, Materials.EYE_OF_ENDER);
	}

	@EventListener
	public void onLogin(LoginEvent e) {
		if (e.getLoginResult() != Result.ALLOWED || !isActive() || e.getAddress() == null) return;
		String ip = e.getAddress().getHostAddress();
		if (ip == null || ip.isBlank()) return;

		long now = System.currentTimeMillis();
		for (Entry<IpAddressMatcher, VpnResult> entry : subnets.entrySet()) {
			VpnResult cached = entry.getValue();
			if (cached.isExpired(now)) {
				subnets.remove(entry.getKey(), cached);
				continue;
			}
			if (entry.getKey().matches(ip)) {
				manageVpn(e, ip, cached);
				return;
			}
		}

		// This provider receives the connecting player's IP. It is configurable and
		// can be disabled; no address is sent when it is disabled or misconfigured.
		if (!getConfig().getBoolean("provider.enabled", true)) return;
		String endpoint = getConfig().getString("provider.endpoint", "https://api.negativity.fr/ip/");
		if (endpoint == null || !endpoint.startsWith("https://")) {
			Adapter.getAdapter().getLogger().warn("VPN checker provider endpoint must use HTTPS; lookup skipped.");
			return;
		}
		VpnResult result = requestResult(endpoint, ip);
		if (result == null) return;
		subnets.put(result.getMatcher(), result);
		manageVpn(e, ip, result);
	}

	private VpnResult requestResult(String endpoint, String ip) {
		HttpURLConnection connection = null;
		try {
			String separator = endpoint.endsWith("/") ? "" : "/";
			URL url = new URL(endpoint + separator + ip);
			connection = (HttpURLConnection) url.openConnection();
			connection.setRequestMethod("GET");
			connection.setConnectTimeout(2000);
			connection.setReadTimeout(2500);
			connection.setUseCaches(false);
			connection.setInstanceFollowRedirects(false);
			connection.setRequestProperty("Accept", "application/json");
			connection.setRequestProperty("User-Agent", "Source-AnticheatVolt/" + Adapter.getAdapter().getVersion());
			if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
			StringBuilder body = new StringBuilder();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					if (body.length() + line.length() > MAX_RESPONSE_CHARS) return null;
					body.append(line);
				}
			}
			Object parsed = new JSONParser().parse(body.toString());
			if (!(parsed instanceof JSONObject)) return null;
			JSONObject json = (JSONObject) parsed;
			if ("500".equals(String.valueOf(json.get("status")))) return null;
			VpnResult result = new VpnResult(json);
			return result.isValidFor(ip) ? result : null;
		} catch (Exception failure) {
			// Reputation providers are best-effort: an outage must never block login.
			Adapter.getAdapter().getLogger().debug("VPN reputation lookup failed: " + failure.getClass().getSimpleName());
			return null;
		} finally {
			if (connection != null) connection.disconnect();
		}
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
		if (!shouldKick && !shouldBan) return;
		String reason = getConfig().getString("message-reason", "Using VPN/Proxy is NOT allowed.");
		if (shouldBan) {
			String banTime = getConfig().getString("vpn.time", "3600");
			long duration = -1L;
			if (banTime != null && !banTime.isBlank()) {
				try {
					duration = Math.multiplyExact(Long.parseLong(banTime.trim()), 1000L);
					if (duration < 0) duration = -1L;
				} catch (NumberFormatException | ArithmeticException invalidDuration) {
					Adapter.getAdapter().getLogger().warn("Invalid VPN sanction duration; using a permanent sanction.");
				}
			}
			BanManager.executeBan(Ban.active(e.getUUID(), reason, "Source AnticheatVolt", SanctionnerType.CONSOLE, duration, "VPN/Proxy", ip));
		} else {
			e.setKickMessage(reason);
			e.setLoginResult(Result.KICK_OTHER);
			Player player = Adapter.getAdapter().getPlayer(e.getUUID());
			if (player != null) player.kick(reason);
		}
	}

	public class VpnResult {
		private final boolean proxy, vpn, hosting;
		private final String ip, code, name;
		private final long fetchedAt;

		public VpnResult(JSONObject data) {
			this.proxy = UniversalUtils.getBoolean(data.get("proxy"));
			this.hosting = UniversalUtils.getBoolean(data.get("hosting"));
			this.vpn = UniversalUtils.getBoolean(data.get("vpn"));
			this.ip = data.get("ip") == null ? "" : data.get("ip").toString();
			this.code = data.get("code") == null ? "" : data.get("code").toString();
			this.name = data.get("name") == null ? "" : data.get("name").toString();
			this.fetchedAt = System.currentTimeMillis();
		}

		public boolean isHosting() { return hosting; }
		public boolean isProxy() { return proxy; }
		public boolean isVPN() { return vpn; }
		public String getIp() { return ip; }
		public String getCode() { return code; }
		public String getName() { return name; }
		public IpAddressMatcher getMatcher() { return new IpAddressMatcher(ip); }
		private boolean isExpired(long now) { return now - fetchedAt > CACHE_TTL_MILLIS; }
		private boolean isValidFor(String requestedIp) {
			return !ip.isBlank() && ip.equalsIgnoreCase(requestedIp) && !code.isBlank() && !name.isBlank();
		}
	}
}
