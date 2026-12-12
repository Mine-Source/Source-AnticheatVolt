package com.sourcevolt.anticheatvolt.universal.detections.keys;

import java.nio.file.Path;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;

public enum CheatKeys implements IDetectionKey<CheatKeys> {

	ALL("ALL"),
	AIM_BOT("AIMBOT"),
	AIR_JUMP("AIRJUMP"),
	AIR_PLACE("AIRPLACE"),
	ANTI_KNOCKBACK("ANTIKNOCKBACK"),
	ANTI_POTION("ANTIPOTION"),
	AUTO_CLICK("AUTOCLICK"),
	AUTO_STEAL("AUTOSTEAL"),
	CHAT("CHAT"),
	CRITICAL("CRITICAL"),
	ELYTRA_FLY("ELYTRAFLY", Version.V1_9),
	FAST_BOW("FASTBOW"),
	FAST_EAT("FASTEAT"),
	FAST_LADDER("FASTLADDER"),
	FAST_PLACE("FASTPLACE"),
	FAST_STAIRS("FASTSTAIRS"),
	FLY("FLY"),
	FORCEFIELD("FORCEFIELD"),
    GROUND_SPOOF("GROUNDSPOOF"),
	INCORRECT_PACKET("INCORRECTPACKET"),
	INVENTORY_MOVE("INVENTORYMOVE"),
	JESUS("JESUS"),
	NO_FALL("NOFALL"),
	NO_PITCH_LIMIT("NOPITCHLIMIT"),
	NO_SLOW_DOWN("NOSLOWDOWN"),
	NO_WEB("NOWEB"),
	NUKER("NUKER"),
	MOTION("MOTION"),
	PINGSPOOF("PINGSPOOF"),
	PHASE("PHASE"),
	REACH("REACH"),
	REGEN("REGEN"),
	SCAFFOLD("SCAFFOLD"),
	SNEAK("SNEAK"),
	SPEED("SPEED"),
	STRAFE("STRAFE"),
	SPIDER("SPIDER"),
	STEP("STEP"),
	SUPER_KNOCKBACK("SUPERKNOCKBACK"),
	TIMER("TIMER"),
	UNEXPECTED_PACKET("UNEXPECTEDPACKET"),
	XRAY("XRAY");

	public static final String BUNDLED_MODULES_BASE = "/modules/";
	/**
	 * Legacy path constant. Runtime code should use {@link #getModuleFolder()} so
	 * enum initialization remains safe before the platform adapter is installed.
	 */
	@Deprecated
	public static final Path MODULE_FOLDER = resolveModuleFolder();

	public static Path getModuleFolder() {
		return resolveModuleFolder();
	}

	private static Path resolveModuleFolder() {
		Adapter adapter = Adapter.getAdapter();
		return adapter == null ? Path.of("modules")
				: adapter.getDataFolder().toPath().resolve("modules");
	}
	
	public static CheatKeys fromLowerKey(String name) {
		if(name == null)
			return null;
		for (CheatKeys c : values()) {
			if (c.getLowerKey().equalsIgnoreCase(name))
				return c;
		}
		return null;
	}
	
	private final String key;
	private final Version minVersion;
	
	private CheatKeys(String key) {
		this(key, Version.V1_8);
	}
	
	private CheatKeys(String key, Version minVersion) {
		this.key = key;
		this.minVersion = minVersion;
	}
	
	@Override
	public String getKey() {
		return key;
	}

	@Override
	public Version getMinVersion() {
		return minVersion;
	}
	
	@Override
	public String toString() {
		return getLowerKey();
	}
	
	@Override
	public Path getFolder() {
		return getModuleFolder();
	}

	@Override
	public String getPathBundle() {
		return BUNDLED_MODULES_BASE;
	}
}
