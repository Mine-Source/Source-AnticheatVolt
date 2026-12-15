package com.sourcevolt.anticheatvolt.api;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.IronGolem;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.anticheat.PlayerCheatAlertEvent;
import com.sourcevolt.anticheatvolt.api.events.anticheat.PlayerPacketsClearEvent;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;
import com.sourcevolt.anticheatvolt.api.movement.BlockPlacementHistory;
import com.sourcevolt.anticheatvolt.api.movement.MovementCalibrationHistory;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;
import com.sourcevolt.anticheatvolt.api.protocols.CheckProcessor;
import com.sourcevolt.anticheatvolt.api.protocols.ViolationLedger;
import com.sourcevolt.anticheatvolt.common.protocols.checkprocessor.PingSpoofCheckProcessor;
import com.sourcevolt.anticheatvolt.common.protocols.checkprocessor.ScaffoldRiseCheckProcessor;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.FlyingReason;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccountManager;
import com.sourcevolt.anticheatvolt.universal.bedrock.BedrockPlayerManager;
import com.sourcevolt.anticheatvolt.universal.bypass.BypassManager;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatCategory;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatDescription;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatHover;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.detections.keys.IDetectionKey;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;
import com.sourcevolt.anticheatvolt.universal.playerModifications.PlayerModificationsManager;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;

public class VoltPlayer {

	private static final Map<UUID, VoltPlayer> SOURCE_ANTICHEAT_VOLT_PLAYERS = new ConcurrentHashMap<>();
	private static final Map<UUID, Player> PLAYERS = new ConcurrentHashMap<>();

	private final UUID playerId;
	private final Player p;

	public ArrayList<CheckProcessor> checkProcessors = new ArrayList<>();
	public HashMap<CheatKeys, List<PlayerCheatAlertEvent>> alertNotShowed = new HashMap<>();
	public HashMap<String, String> mods = new HashMap<>();

	// packets
	public Object2IntMap<PacketType> packets = new Object2IntArrayMap<>();
	public int lastClick = 0, invincibilityTicks = 0;

	// setBack
	public int noFallDamage = 0, idWaitingAppliedVelocity = -1;
	public Material eatMaterial = null;
	public List<PotionEffect> potionEffects = new ArrayList<>();

	// detection and bypass
	public long loginTime;
	public int rightBlockClick = 0, leftBlockClick = 0, entityClick = 0, leftCancelled = 0, leftFinished = 0, iceCounter = 0, blockAbove = 0, ticks = 0;
	public FlyingReason flyingReason = FlyingReason.REGEN;
	public boolean isOnLadders = false, isTeleporting = false, cancelNextFlyingPacket = false;
	public List<Location> lastLocations = new ArrayList<>();
	public ConcurrentHashMap<IDetectionKey<?>, CheckData> checkDatas = new ConcurrentHashMap<>();

	public Location delta = new Location(null, 0, 0, 0), lastDelta = new Location(null, 0, 0, 0);
	// Final native Paper movement outcome, consumed by the packet observer.
	public Location nativeMoveFrom, nativeMoveTo;
	/** Bounded final Paper PlayerMoveEvent destinations used by prediction and latency analysis. */
	public final MovementHistory movementHistory = new MovementHistory();
	/** Recent block placements observed by Paper, not inferred from client coordinates. */
	public final BlockPlacementHistory blockPlacementHistory = new BlockPlacementHistory();
	/** Shadow-only movement prediction residuals for trace-driven calibration. */
	public final MovementCalibrationHistory movementCalibrationHistory = new MovementCalibrationHistory();
	/** Structured, bounded evidence and per-check decaying VL for this session. */
	public final ViolationLedger violationLedger = new ViolationLedger();
	public boolean nativeMoveCancelled;
	public boolean nativeMovePreprocessed;
	public boolean nativeMoveTickPreIncremented;
	public long nativeMoveTickAtNanos;
	public long nativeMoveAtNanos;
	public long lastMovementCalibrationGameTick = Long.MIN_VALUE;
	public String lastMovementCalibrationWorld;
	public double movementCalibrationVelocityX, movementCalibrationVelocityY, movementCalibrationVelocityZ;
	public boolean movementCalibrationVelocityInitialized;
	public boolean movementCalibrationVelocityOverridePending;
	public long movementCalibrationVelocityOverrideTick = Long.MIN_VALUE;

	// content
	public Content<List<Double>> listDoubles = new Content<>();
	public Content<Boolean> booleans = new Content<>();
	public Content<Double> doubles = new Content<>();
	public Content<Integer> ints = new Content<>();
	public Content<Long> longs = new Content<>();

	// general values
	public boolean isInFight = false, isFreeze = false, isUsingSlimeBlock = false, isUsingJumpBoost = false, isInvisible = false, shouldCheckSensitivity = true,
			buggedVersion = false, hadValidPing = false;
	public volatile boolean isAttacking = false;
	private boolean isBedrockPlayer = false;
	private volatile boolean disconnecting = false;
	/** Set when inbound packet observation is dropped so checks can skip contaminated samples. */
	private final AtomicBoolean packetInspectionGap = new AtomicBoolean();
	private volatile long lastAttackAtNanos = Long.MIN_VALUE;
	public double sensitivity = 0.0;
	private String clientName, invincibilityReason = "";
	private @Nullable ScheduledTask fightCooldownTask;

	public VoltPlayer(Player p) {
		this.p = p;
		this.playerId = p.getUniqueId();
		this.loginTime = System.currentTimeMillis();
		this.clientName = "Not loaded";
		this.isBedrockPlayer = BedrockPlayerManager.isBedrockPlayer(p.getUniqueId());
		
		// add processors like this: checkProcessors.add(new
		// SpiderExampleCheckProcessor(this));
		checkProcessors.add(new ScaffoldRiseCheckProcessor(this));
		checkProcessors.add(new PingSpoofCheckProcessor(this));
		checkProcessors.forEach(CheckProcessor::begin);
	}

	private void load() {
		VoltAccountManager accManager = Adapter.getAdapter().getAccountManager();
		accManager.get(getUUID()).thenAccept(account -> {
			if (account == null) {
				return;
			}
			// Account storage may complete on an I/O thread. Player metadata is
			// platform state and must only be read on the owning entity scheduler.
			Scheduler.getInstance().runEntity(p, () -> {
				if (disconnecting || !p.isOnline()) {
					return;
				}
				account.setPlayerName(p.getName());
				String remoteIp = p.getIP();
				// An unavailable socket address is unknown, not a replacement value.
				// Preserve the last known account address instead of persisting null.
				if (remoteIp != null && !remoteIp.isBlank()) {
					account.setIp(remoteIp);
				}
				accManager.save(playerId);
			});
		});
	}
	
	/**
	 * Get the SourceAnticheatVolt account of the player
	 * 
	 * @return the sourceanticheatvolt account
	 */
	public VoltAccount getAccount() {
		return VoltAccount.get(playerId);
	}

	/**
	 * Get the player UUID
	 * 
	 * @return the player UUID
	 */
	public UUID getUUID() {
		return playerId;
	}

	/**
	 * Get the player name
	 * 
	 * @return the player name
	 */
	public String getName() {
		return getPlayer().getName();
	}

	/**
	 * Check if it's a bedrock player
	 * 
	 * @return true if the player connect from bedrock
	 */
	public boolean isBedrockPlayer() {
		return isBedrockPlayer;
	}

	/**
	 * Check for general reason. If this return false, no check would be applied.
	 * 
	 * @return true if can be checked
	 */
	public boolean canBeCheck() {
		if (SourceAnticheatVolt.tpsDrop || buggedVersion || disconnecting)
			return false;
		if (invincibilityTicks > 0)
			return false;
		if (isFreeze)
			return false;
		if(SourceAnticheatVolt.hasBypass && Perm.hasPerm(this, Perm.BYPASS_ALL))
			return false;
		if (SourceAnticheatVolt.tpsDropStop > Adapter.getAdapter().getLastTPS()) // to make TPS go upper
			return false;
		Player p = getPlayer();
		if (p.getGameMode().equals(GameMode.SPECTATOR) || p.getGameMode().equals(GameMode.CREATIVE))
			return false;
		if(!hadValidPing) {
			if(hadValidPing = (p.getPing() > 0)) {
				return false;
			}
		}
		return true;
	}
	
	/**
	 * Check if the player have be detected for the given cheat It also check for
	 * bypass and TPS drop
	 * 
	 * @param c the cheat which we are trying to detect
	 * @return true if the player can be detected
	 */
	public boolean hasDetectionActive(Cheat c) {
		if(!canBeCheck())
			return false;
		if (!c.isActive())
			return false;
		if (isInFight && c.hasOption(CheatDescription.NO_FIGHT))
			return false;
		if (c.isDisabledForBedrock() && BedrockPlayerManager.isBedrockPlayer(getUUID()))
			return false;
		if (c.isDisabledForJava() && !BedrockPlayerManager.isBedrockPlayer(getUUID()))
			return false;
		if(SourceAnticheatVolt.hasBypass && (Perm.hasPerm(this, "bypass." + c.getKey().getLowerKey())))
			return false;
		Player p = getPlayer();
		if (c.getCheatCategory().equals(CheatCategory.MOVEMENT)) {
			if (PlayerModificationsManager.shouldIgnoreMovementChecks(p))
				return false;
			if (!p.getWorld().isChunkLoaded(p.getLocation()))
				return false;
		}
		if (c.getKey().equals(CheatKeys.FLY) && PlayerModificationsManager.canFly(p))
			return false;
		if (BypassManager.hasBypass(p, c))
			return false;
		return p.getPing() < c.getMaxAlertPing();
	}

	public String getWhyDetectionNotActive(Cheat c) {
		if (!c.isActive())
			return "Cheat disabled";
		if (SourceAnticheatVolt.tpsDrop)
			return "TPS drop";
		if (disconnecting)
			return "Disconnecting";
		if (buggedVersion)
			return "Bugged Version (1.19)";
		if (invincibilityTicks > 0)
			return "Player invincibility: " + invincibilityReason;
		if (isInFight && c.hasOption(CheatDescription.NO_FIGHT))
			return "In fight";
		if (c.isDisabledForBedrock() && BedrockPlayerManager.isBedrockPlayer(getUUID()))
			return "Bedrock user";
		if (c.isDisabledForJava() && !BedrockPlayerManager.isBedrockPlayer(getUUID()))
			return "Java user";
		if(SourceAnticheatVolt.hasBypass && (Perm.hasPerm(VoltPlayer.getVoltPlayer(p), "bypass." + c.getKey().getLowerKey())
				|| Perm.hasPerm(VoltPlayer.getVoltPlayer(p), Perm.BYPASS_ALL)))
			return "Bypass permission";
		double tps = Adapter.getAdapter().getLastTPS();
		if (SourceAnticheatVolt.tpsDropStop > tps) // to make TPS go upper
			return "Low TPS " + tps;
		Player p = getPlayer();
		if (p.getGameMode().equals(GameMode.SPECTATOR) || p.getGameMode().equals(GameMode.CREATIVE))
			return "Not in survival";
		if (c.getCheatCategory().equals(CheatCategory.MOVEMENT)) {
			if (PlayerModificationsManager.shouldIgnoreMovementChecks(p))
				return "Should ignore movement";
			if (!p.getWorld().isChunkLoaded(p.getLocation()))
				return "Chunk not loaded";
		}
		if (c.getKey().equals(CheatKeys.FLY) && PlayerModificationsManager.canFly(p))
			return "Allowed to fly";
		if (BypassManager.hasBypass(p, c))
			return "Has bypass";
		if(!hadValidPing)
			return "Not valid ping yet";
		if (p.getPing() > c.getMaxAlertPing())
			return "Too high ping (" + p.getPing() + " > " + c.getMaxAlertPing() + ")";
		return "Unknown";
	}

	public void addInvincibilityTicks(int amount, String reason) {
		this.invincibilityTicks += amount;
		this.invincibilityReason = reason;
	}

	public int getInvincibilityTicks() {
		return invincibilityTicks;
	}

	public void downInvincibilityTicks() {
		if (invincibilityTicks > 0)
			this.invincibilityTicks--;
	}

	/**
	 * Get warn of the cheat
	 * 
	 * @param c the cheat
	 * @return the number of warn made by the given cheat
	 */
	public long getWarn(Cheat c) {
		return getAccount().getWarn(c);
	}

	/**
	 * Get all warn of the cheat
	 * 
	 * @param c the cheat
	 * @return the number of warn made by the given cheat
	 */
	public long getAllWarn(Cheat c) {
		return getWarn(c);
	}

	/**
	 * Get the player
	 * 
	 * @return the player
	 */
	public Player getPlayer() {
		return p;
	}

	/**
	 * Get the name of the client such as vanilla/fabric...
	 * 
	 * @return client name
	 */
	public String getClientName() {
		return clientName;
	}

	/**
	 * Set the name of the client such as vanilla/fabric...
	 * 
	 * @param clientName the new client name
	 */
	public void setClientName(String clientName) {
		this.clientName = clientName;
	}

	/** Estimates one-way transit from Bukkit's round-trip ping, rounded conservatively. */
	static int estimateOneWayLatencyMillis(int roundTripPingMillis) {
		int bounded = Math.min(2_000, Math.max(0, roundTripPingMillis));
		return (bounded + 1) / 2;
	}

	public int getEstimatedOneWayLatencyMillis() {
		return estimateOneWayLatencyMillis(p.getPing());
	}

	/** Server-owned rewind target; client packet timestamps are never accepted. */
	public long getPingedTimestampNanos() {
		int oneWayMillis = estimateOneWayLatencyMillis(p.getPing());
		return System.nanoTime() - oneWayMillis * 1_000_000L;
	}

	public MovementHistory.Frame getPingedMovementFrame() {
		MovementHistory.Frame frame = movementHistory.atOrBefore(getPingedTimestampNanos());
		String currentWorld = p.getWorld() == null ? null : p.getWorld().getName();
		return frame != null && isSameWorld(frame.world, currentWorld) ? frame : null;
	}

	public Location getPingedLocation() {
		int oneWayMillis = estimateOneWayLatencyMillis(p.getPing());
		MovementHistory.Frame frame = movementHistory.atOrBefore(getPingedTimestampNanos());
		String currentWorld = p.getWorld() == null ? null : p.getWorld().getName();
		if (frame != null && isSameWorld(frame.world, currentWorld)) {
			return new Location(p.getWorld(), frame.x, frame.y, frame.z, frame.yaw, frame.pitch);
		}
		if (lastLocations.isEmpty() || currentWorld == null) {
			return p.getLocation();
		}
		int index = getPingedHistoryIndex(lastLocations.size(), oneWayMillis);
		// Legacy history is not world-scoped. Walk backward only through samples
		// that belong to the current world; never rewind a player into another world.
		for (int i = index; i >= 0; i--) {
			Location candidate = lastLocations.get(i);
			if (candidate != null && candidate.getWorld() != null
					&& isSameWorld(candidate.getWorld().getName(), currentWorld)) {
				return candidate;
			}
		}
		return p.getLocation();
	}

	static boolean isSameWorld(String historicalWorld, String currentWorld) {
		return historicalWorld != null && currentWorld != null && historicalWorld.equals(currentWorld);
	}

	/**
	 * Resolves the historical movement sample matching the player's ping.
	 * History is ordered oldest-to-newest, so zero ping selects the newest sample.
	 */
	static int getPingedHistoryIndex(int historySize, int pingMillis) {
		if (historySize <= 0) {
			return -1;
		}
		int ticksBack = Math.max(0, pingMillis) / 50;
		return Math.max(0, historySize - 1 - ticksBack);
	}

	/**
	 * Kick the player after a ban
	 * 
	 * @param reason the reason of kick
	 * @param time   the time of the ban which make the kick
	 * @param by     who kick the player
	 * @param def    if the ban is definitive
	 */
	public void kickPlayer(String reason, String time, String by, boolean def) {
		getPlayer().kick(Messages.getMessage(getPlayer(), "ban.kick_" + (def ? "def" : "time"), "%reason%", reason, "%time%", String.valueOf(time), "%by%", by));
	}

	/**
	 * Add multiple warn
	 * 
	 * @param c           the cheat which create alert
	 * @param reliability the reliability of all warn
	 * @param amount      the amount of alert
	 * @return old warn amount or -1 if nothing added
	 */
	public long addWarn(Cheat c, int reliability, long amount) {
		if (invincibilityTicks > 0 || c.getReliabilityAlert() > reliability)
			return -1;
		VoltAccount account = getAccount();
		long old = account.getWarn(c);
		account.setWarnCount(c, old + amount);
		int confidence = Math.max(0, Math.min(100, reliability));
		long severity = Math.max(1L, Math.min(100L, amount));
		String evidence = "amount=" + amount + "; ping=" + p.getPing() + "; reliability=" + reliability;
		violationLedger.record(c.getKey().getLowerKey(), confidence, severity, evidence, System.nanoTime());
		Adapter.getAdapter().getAccountManager().save(getUUID());
		return old;
	}

	/**
	 * Set a new value for the amount of alert of the given cheat
	 * 
	 * @param c      the cheat
	 * @param alerts the new amount of alert
	 */
	public void setWarn(Cheat c, int alerts) {
		VoltAccount account = getAccount();
		account.setWarnCount(c, alerts);
		Adapter.getAdapter().getAccountManager().save(account.getPlayerId());
	}

	/**
	 * Call {@link PlayerPacketsClearEvent} and then clear all packets
	 */
	public void clearPackets() {
		EventManager.callEvent(new PlayerPacketsClearEvent(getPlayer(), this));
		packets.clear();
	}

	/**
	 * Get the reason of the given cheat
	 * 
	 * @param c the cheat
	 * @return the reason
	 */
	public String getReason(@Nullable Cheat c) {
		String n = "";
		for (Cheat all : Cheat.values())
			if (getAllWarn(all) > 5 && all.isActive())
				n += (n.equals("") ? "" : ", ") + all.getName();
		if (c != null && !n.contains(c.getName()))
			n += (n.equals("") ? "" : ", ") + c.getName();
		return n;
	}

	/**
	 * Compile and return all cheat alert for each cheat
	 * 
	 * @return all cheat alert
	 */
	public List<PlayerCheatAlertEvent> getAlertForAllCheat() {
		final List<PlayerCheatAlertEvent> list = new ArrayList<>();
		alertNotShowed.forEach((c, listAlerts) -> {
			if (!listAlerts.isEmpty())
				list.add(getAlertForCheat(Cheat.forKey(c), listAlerts));
		});
		return list;
	}

	/**
	 * Compile the list of alert into one of the given cheat
	 * 
	 * @param c    the cheat of all alert
	 * @param list all last alert of the cheat
	 * @return a new alert, summary of all others
	 */
	public PlayerCheatAlertEvent getAlertForCheat(Cheat c, List<PlayerCheatAlertEvent> list) {
		int nb = 0, nbConsole = 0;
		HashMap<Integer, Integer> relia = new HashMap<>();
		HashMap<Integer, Integer> ping = new HashMap<>();
		ReportType type = ReportType.INFO;
		boolean hasRelia = false;
		CheatHover hoverProof = null;
		for (PlayerCheatAlertEvent e : list) {
			if (e == null)
				continue;
			nb += e.getNbAlert();

			relia.put(e.getReliability(), relia.getOrDefault(e.getReliability(), 0) + 1);

			ping.put(e.getPing(), ping.getOrDefault(e.getPing(), 0) + 1);

			if (e.getReportType().isStronger(type))
				type = e.getReportType();

			hasRelia = e.hasManyReliability() || hasRelia;

			if (hoverProof == null && e.getHover() != null)
				hoverProof = e.getHover();

			nbConsole += e.getNbAlertConsole();
			e.clearNbAlertConsole();
		}
		// Don't to 100% each times that there is more than 2 alerts, we made a summary,
		// and a the nb of alert to upgrade it
		int newRelia = UniversalUtils.parseInPorcent(UniversalUtils.sum(relia) + nb);
		int newPing = UniversalUtils.sum(ping);
		PlayerCheatAlertEvent first = list.get(0);
		// tried to get check and proof for one, such as we can't show multiple
		return new PlayerCheatAlertEvent(type, p, c, newRelia, hasRelia, newPing, first.getCheckName(), first.getProof(), hoverProof, nb, nbConsole);
	}

	/**
	 * Save and destroy SourceAnticheatVolt player and account
	 */
	public void destroy() {
		checkProcessors.forEach(CheckProcessor::stop);
		if (fightCooldownTask != null) {
			fightCooldownTask.cancel();
			fightCooldownTask = null;
		}
		isInFight = false;
		nativeMoveFrom = null;
		nativeMoveTo = null;
		nativeMoveCancelled = false;
		nativeMovePreprocessed = false;
		nativeMoveTickPreIncremented = false;
		nativeMoveTickAtNanos = 0L;
		nativeMoveAtNanos = 0L;
		lastLocations.clear();
		movementHistory.clear();
		blockPlacementHistory.clear();
		movementCalibrationHistory.clear();
		lastMovementCalibrationGameTick = Long.MIN_VALUE;
		lastMovementCalibrationWorld = null;
		movementCalibrationVelocityX = movementCalibrationVelocityY = movementCalibrationVelocityZ = 0.0D;
		movementCalibrationVelocityInitialized = false;
		movementCalibrationVelocityOverridePending = false;
		movementCalibrationVelocityOverrideTick = Long.MIN_VALUE;
		violationLedger.clear();
		// The per-player compensated world is no longer observable after the
		// player leaves. Release its cached blocks and temporary rollback overlay.
		if (p != null && p.getWorld() != null) {
			p.getWorld().clearBlockHistory();
		}
		VoltAccountManager accountManager = Adapter.getAdapter().getAccountManager();
		// Saving is asynchronous. Do not evict the cached account before the
		// storage future completes, otherwise implementations that resolve the
		// account from their cache can race the write and lose the final state.
		accountManager.save(playerId).whenComplete((ignored, failure) -> {
			// A reconnect may already have created a new lifecycle for this UUID.
			// Its account must remain cached for the active session.
			if (SOURCE_ANTICHEAT_VOLT_PLAYERS.get(playerId) != this) {
				accountManager.dispose(playerId);
			}
		});
	}

	/**
	 * Make the player currently in fight
	 */
	public void fight() {
		isInFight = true;
		if (fightCooldownTask != null)
			fightCooldownTask.cancel();
		fightCooldownTask = Scheduler.getInstance().runEntityDelayed(getPlayer(), this::unfight, 100);
	}

	/**
	 * Make the player no longer in fight
	 */
	public void unfight() {
		isInFight = false;
		if (fightCooldownTask != null) {
			fightCooldownTask.cancel();
			fightCooldownTask = null;
		}
	}

	/**
	 * Get active check processors
	 * 
	 * @return all checks processors
	 */
	public ArrayList<CheckProcessor> getCheckProcessors() {
		return checkProcessors;
	}

	/**
	 * Check if the player is target by a golem
	 * 
	 * @return true if at least one golem target the player
	 */
	public boolean isTargetByIronGolem() {
		for (Entity et : p.getWorld().getEntities())
			if (et instanceof IronGolem)
				if (((IronGolem) et).getTarget() != null && ((IronGolem) et).getTarget().equals(getPlayer()))
					return true;
		return false;
	}

	/**
	 * Create ban effect
	 */
	public void banEffect() {
		// TODO add ban effect
	}

	public int getClick() {
		return rightBlockClick + leftBlockClick + entityClick;
	}

	public void clearClick() {
		rightBlockClick = 0;
		leftBlockClick = 0;
		entityClick = 0;
		leftCancelled = 0;
		leftFinished = 0;
	}

	/**
	 * Check if user is disconnecting
	 * 
	 * @return true is disconnecting
	 */
	public boolean isDisconnecting() {
		return disconnecting;
	}

	/** Marks a packet-observation gap from the Netty event loop. */
	public void markPacketInspectionGap() {
		packetInspectionGap.set(true);
	}

	/** Consumes a packet-observation gap on the owning entity scheduler. */
	public boolean consumePacketInspectionGap() {
		return packetInspectionGap.getAndSet(false);
	}

	/** Records the monotonic time of the most recent actual entity attack. */
	public void markAttacking() {
		lastAttackAtNanos = System.nanoTime();
		isAttacking = true;
	}

	/** True only during the five-tick window following a real ATTACK action. */
	public boolean isAttacking() {
		long lastAttack = lastAttackAtNanos;
		if (lastAttack == Long.MIN_VALUE) return false;
		long elapsed = System.nanoTime() - lastAttack;
		boolean active = elapsed >= 0L && elapsed <= 250_000_000L;
		isAttacking = active;
		return active;
	}

	/**
	 * Change is user is disconnecting
	 * 
	 * @param disconnecting true if disconnect
	 */
	public void setDisconnecting(boolean disconnecting) {
		this.disconnecting = disconnecting;
	}
	
	/**
	 * Get ticks since the player joins.<br>
	 * They are given by the player.
	 * 
	 * @return ticks
	 */
	public int getTicks() {
		return ticks;
	}
	
	/**
	 * Add one ticks since the player join
	 * 
	 * @param ticks
	 */
	public void addTick() {
		this.ticks++;
	}

	public <D extends CheckData> D getCheckData(Cheat cheat) {
		return (D) this.checkDatas.computeIfAbsent(cheat.getKey(), a -> cheat.getCheckDataCreator().apply(this));
	}

	/**
	 * Get the SourceAnticheatVolt Player or create a new one
	 * 
	 * @param p the player which we are looking for it's VoltPlayer
	 * @return the sourceanticheatvolt player
	 */
	public static VoltPlayer getVoltPlayer(Player p) {
		return SOURCE_ANTICHEAT_VOLT_PLAYERS.computeIfAbsent(p.getUniqueId(), uuid -> {
			VoltPlayer np = new VoltPlayer(p);
			np.load();
			return np;
		});
	}

	/**
	 * Get the SourceAnticheatVolt Player or create a new one
	 * 
	 * @param uuid the player UUID
	 * @param call a creator of a new player
	 * @return the sourceanticheatvolt player
	 */
	public static VoltPlayer getVoltPlayer(UUID uuid, Callable<Player> call) {
		return SOURCE_ANTICHEAT_VOLT_PLAYERS.computeIfAbsent(uuid, playerId -> {
			VoltPlayer np = new VoltPlayer(getPlayer(playerId, call));
			np.load();
			return np;
		});
	}

	/**
	 * Get the sourceanticheatvolt player in cache of the given UUID
	 * 
	 * @param playerId the player UUID
	 * @return the sourceanticheatvolt player
	 */
	public static VoltPlayer getCached(UUID playerId) {
		return SOURCE_ANTICHEAT_VOLT_PLAYERS.get(playerId);
	}

	/**
	 * Get all uuid and their sourceanticheatvolt players
	 * 
	 * @return sourceanticheatvolt players
	 */
	public static Map<UUID, VoltPlayer> getAllPlayers() {
		return SOURCE_ANTICHEAT_VOLT_PLAYERS;
	}

	public static List<VoltPlayer> getAllVoltPlayers() {
		return new ArrayList<>(SOURCE_ANTICHEAT_VOLT_PLAYERS.values());
	}

	/**
	 * Remove the player from cache
	 * 
	 * @param playerId the player UUID
	 */
	public static void removeFromCache(UUID playerId) {
		VoltPlayer cached = SOURCE_ANTICHEAT_VOLT_PLAYERS.remove(playerId);
		if (cached != null) {
			cached.destroy();
		}
		PLAYERS.remove(playerId);
	}

	/**
	 * Remove a cached player only when it is still the same lifecycle instance.
	 * This prevents a delayed quit cleanup from deleting a fast reconnect.
	 */
	public static void removeFromCache(UUID playerId, VoltPlayer expected) {
		if (expected != null && SOURCE_ANTICHEAT_VOLT_PLAYERS.remove(playerId, expected)) {
			expected.destroy();
			PLAYERS.remove(playerId, expected.getPlayer());
		}
	}

	public static Player getPlayer(UUID playerId) {
		return PLAYERS.get(playerId);
	}

	public static Player getPlayer(UUID playerId, Callable<Player> call) {
		return PLAYERS.computeIfAbsent(playerId, (a) -> {
			try {
				return call.call();
			} catch (Exception e) {
				e.printStackTrace();
			}
			return null;
		});
	}
}
