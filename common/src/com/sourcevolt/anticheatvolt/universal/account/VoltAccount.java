package com.sourcevolt.anticheatvolt.universal.account;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.checkerframework.checker.nullness.qual.NonNull;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Minerate;
import com.sourcevolt.anticheatvolt.universal.TranslatedMessages;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.Report;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

/**
 * Contains player-related data that can be accessed when the player is offline.
 */
public final class VoltAccount {

	/** Maximum report history retained per player account. */
	public static final int MAX_STORED_REPORTS = 1_024;

	private final UUID playerId;
	private String lang, playerName, ip;
	private final Minerate minerate;
	private int mostClicksPerSecond;
	private final List<Report> reports;
	private final Map<String, Long> warns;
	private final long creationTime;
	private boolean inBanning = false, isMcLeaks = false, showAlert = true;

	public VoltAccount(UUID playerId) {
		this(playerId, null, TranslatedMessages.getDefaultLang(), new Minerate(), 0, new HashMap<>(), new ArrayList<>(), "0.0.0.0", System.currentTimeMillis(), true);
	}

	public VoltAccount(UUID playerId, String playerName, String lang, Minerate minerate, int mostClicksPerSecond, Map<String, Long> warns, List<Report> reports, String ip, long creationTime, boolean showAlert) {
		this.playerId = playerId;
		this.playerName = playerName;
		this.lang = lang;
		this.minerate = minerate;
		this.mostClicksPerSecond = mostClicksPerSecond;
		this.warns = new ConcurrentHashMap<>(warns);
		this.reports = reports == null ? new ArrayList<>() : new ArrayList<>(reports);
		synchronized (this.reports) {
			while (this.reports.size() > MAX_STORED_REPORTS) {
				this.reports.remove(0);
			}
		}
		this.ip = ip;
		this.creationTime = creationTime;
		this.showAlert = showAlert;
		Special mcLeaks = Special.forKey(SpecialKeys.MC_LEAKS);
		if (mcLeaks != null && mcLeaks.isActive()) {
			UniversalUtils.isUsingMcLeaks(playerId).thenAccept(isUsingMcLeaks -> {
				this.isMcLeaks = isUsingMcLeaks;
			});
		}
	}

	public UUID getPlayerId() {
		return playerId;
	}
	
	public String getPlayerName() {
		return playerName;
	}
	
	public void setPlayerName(String playerName) {
		this.playerName = playerName;
	}
	
	public String getLang() {
		return lang;
	}

	public void setLang(String lang) {
		this.lang = lang;
	}

	public Minerate getMinerate() {
		return minerate;
	}

	public int getMostClicksPerSecond() {
		return mostClicksPerSecond;
	}

	public void setMostClicksPerSecond(int mostClicksPerSecond) {
		this.mostClicksPerSecond = mostClicksPerSecond;
	}

	public long getWarn(Cheat cheat) {
		return getWarn(cheat.getKey());
	}

	public long getWarn(CheatKeys cheatKey) {
		return getWarn(cheatKey.getLowerKey());
	}

	public long getWarn(String cheatKey) {
		return warns.getOrDefault(cheatKey, 0l);
	}

	public void setWarnCount(Cheat cheat, long count) {
		setWarnCount(cheat.getKey(), count);
	}

	public void setWarnCount(CheatKeys cheatKey, long count) {
		setWarnCount(cheatKey.getLowerKey(), count);
	}

	public void setWarnCount(String cheatKey, long count) {
		warns.put(cheatKey, count);
	}
	
	public long countAllWarns() {
		return warns.values().stream().reduce(0l, Long::sum);
	}

	public Map<String, Long> getAllWarns() {
		return Collections.unmodifiableMap(new HashMap<>(warns));
	}

	@NonNull
	public static VoltAccount get(UUID accountId) {
		return Adapter.getAdapter().getAccountManager().getNow(accountId);
	}
	
	public List<Report> getReports() {
		return reports;
	}

	/** Adds a report while retaining only the newest account history entries. */
	public void addReport(Report report) {
		addReportToHistory(reports, report);
	}

	static void addReportToHistory(List<Report> history, Report report) {
		if (history == null || report == null) {
			throw new IllegalArgumentException("Report history and report must be non-null");
		}
		synchronized (history) {
			while (history.size() >= MAX_STORED_REPORTS) {
				history.remove(0);
			}
			history.add(report);
		}
	}

	public long getCreationTime() {
		return creationTime;
	}
	
	public boolean isMcLeaks() {
		return isMcLeaks;
	}
	
	public void setInBanning(boolean b) {
		this.inBanning = b;
	}

	public boolean isInBanning() {
		return inBanning;
	}
	
	public boolean isShowAlert() {
		return showAlert;
	}
	
	public void setShowAlert(boolean showAlert) {
		this.showAlert = showAlert;
	}
	
	public String getIp() {
		return ip;
	}
	
	public void setIp(String ip) {
		this.ip = ip;
	}
}
