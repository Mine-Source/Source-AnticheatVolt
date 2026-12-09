package com.sourcevolt.anticheatvolt.common.special;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map.Entry;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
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

	private static final int MAX_RESPONSE_BYTES = 16_384;
	private static final long CACHE_TTL_MILLIS = TimeUnit.HOURS.toMillis(6);
	private static final long FAILED_LOOKUP_COOLDOWN_MILLIS = TimeUnit.MINUTES.toMillis(5);
	private static final int MAX_FAILED_LOOKUP_ENTRIES = 4096;
	private static final ThreadPoolExecutor LOOKUP_EXECUTOR = new ThreadPoolExecutor(
			1, 2, 30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(128), task -> {
				Thread thread = new Thread(task, "SourceAnticheatVolt-VPN-Lookup");
				thread.setDaemon(true);
				return thread;
			}, new ThreadPoolExecutor.AbortPolicy());

	private final ConcurrentHashMap<IpAddressMatcher, VpnResult> subnets = new ConcurrentHashMap<>();
	private final java.util.Set<String> pendingLookups = ConcurrentHashMap.newKeySet();
	private final ConcurrentHashMap<String, Long> failedLookups = new ConcurrentHashMap<>();

	public VpnChecker() {
		super(SpecialKeys.VPN_CHECKER, Materials.EYE_OF_ENDER);
	}

	@EventListener
	public void onLogin(LoginEvent e) {
		if (!e.getLoginResult().equals(Result.ALLOWED) || !isActive()) {
			return;
		}
		if (e.getAddress() == null || e.getAddress().getHostAddress() == null) {
			return;
		}
		String ip = e.getAddress().getHostAddress();
		long now = System.currentTimeMillis();
		for (Entry<IpAddressMatcher, VpnResult> entry : subnets.entrySet()) {
			VpnResult result = entry.getValue();
			if (result.isExpired(now)) {
				subnets.remove(entry.getKey(), result);
				continue;
			}
			if (entry.getKey().matches(ip)) {
				manageVpn(e, ip, result);
				return;
			}
		}

		// Login events must never wait on an external VPN provider. A cache miss
		// is handled fail-open and refreshed in a bounded background queue.
		scheduleLookup(ip);
	}

	private void scheduleLookup(String ip) {
		long now = System.currentTimeMillis();
		Long retryAt = failedLookups.get(ip);
		if (retryAt != null) {
			if (retryAt > now) {
				return;
			}
			failedLookups.remove(ip, retryAt);
		}
		if (!pendingLookups.add(ip)) {
			return;
		}
		try {
			LOOKUP_EXECUTOR.execute(() -> {
				try {
					lookupAndCache(ip);
				} finally {
					pendingLookups.remove(ip);
				}
			});
		} catch (java.util.concurrent.RejectedExecutionException queueFull) {
			pendingLookups.remove(ip);
			Adapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,
					"VPN lookup queue is full; skipping lookup for this login.");
		}
	}

	private void lookupAndCache(String ip) {
		HttpURLConnection connection = null;
		boolean cached = false;
		try {
			URL url = new URL("https://api.negativity.fr/ip/" + ip);
			connection = (HttpURLConnection) url.openConnection();
			connection.setRequestMethod("GET");
			connection.setUseCaches(false);
			connection.setInstanceFollowRedirects(false);
			connection.setConnectTimeout(2_000);
			connection.setReadTimeout(2_000);
			connection.setRequestProperty("Accept", "application/json");
			connection.setRequestProperty("User-Agent", "Source-AnticheatVolt/" + Adapter.getAdapter().getVersion());
			if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
				return;
			}
			try (InputStream input = connection.getInputStream()) {
				byte[] response = input.readNBytes(MAX_RESPONSE_BYTES + 1);
				if (response.length == 0 || response.length > MAX_RESPONSE_BYTES) {
					return;
				}
				JSONObject json = (JSONObject) new JSONParser().parse(new String(response, StandardCharsets.UTF_8));
				if (json.getOrDefault("status", "200").toString().equalsIgnoreCase("500")) {
					return;
				}
				VpnResult result = new VpnResult(json);
				if (result.isValidFor(ip)) {
					subnets.put(result.getMatcher(), result);
					cached = true;
					failedLookups.remove(ip);
				}
			}
		} catch (ParseException | java.io.IOException | RuntimeException failure) {
			Adapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,
					"VPN provider lookup failed (" + failure.getClass().getSimpleName() + ").");
		} finally {
			if (!cached) {
				if (failedLookups.size() >= MAX_FAILED_LOOKUP_ENTRIES) {
					long now = System.currentTimeMillis();
					failedLookups.entrySet().removeIf(entry -> entry.getValue() <= now);
				}
				if (failedLookups.size() < MAX_FAILED_LOOKUP_ENTRIES) {
					failedLookups.put(ip, System.currentTimeMillis() + FAILED_LOOKUP_COOLDOWN_MILLIS);
				}
			}
			if (connection != null) {
				connection.disconnect();
			}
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
		String reason = getConfig().getString("message-reason");
		if (shouldBan) {
			String banTime = getConfig().getString("vpn.time");
			long duration = -1L;
			if (banTime != null && !banTime.isBlank()) {
				try {
					duration = Math.multiplyExact(Long.parseLong(banTime.trim()), 1000L);
				} catch (NumberFormatException | ArithmeticException invalidDuration) {
					Adapter.getAdapter().getLogger().warn("Invalid VPN sanction duration; using a permanent sanction.");
				}
			}
			BanManager.executeBan(Ban.active(e.getUUID(), reason, "Source AnticheatVolt", SanctionnerType.CONSOLE, duration, "VPN/Proxy", ip));
		} else if (shouldKick) {
			e.setKickMessage(reason);
			e.setLoginResult(Result.KICK_OTHER);
			Player cible = Adapter.getAdapter().getPlayer(e.getUUID());
			if (cible != null) {
				cible.kick(reason);
			}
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

		private boolean isExpired(long now) {
			return now - fetchedAt > CACHE_TTL_MILLIS;
		}

		private boolean isValidFor(String requestedIp) {
			return !ip.isBlank() && ip.equalsIgnoreCase(requestedIp) && !code.isBlank() && !name.isBlank();
		}
	}
}
