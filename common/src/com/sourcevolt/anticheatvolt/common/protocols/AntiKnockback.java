package com.sourcevolt.anticheatvolt.common.protocols;

import java.util.function.Consumer;

import com.sourcevolt.anticheatvolt.api.GameMode;
import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.block.BlockFace;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.maths.Expression;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityVelocity;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData.DataType;
import com.sourcevolt.anticheatvolt.universal.verif.data.DataCounter;
import com.sourcevolt.anticheatvolt.universal.verif.data.DoubleDataCounter;

public class AntiKnockback extends Cheat {

	private static final int MAX_OBSERVATION_TICKS = 80;

	public static final DataType<Double> DISTANCE_DAMAGE = new DataType<Double>("distance_damage",
			"Distance after Damage", () -> new DoubleDataCounter());

	public AntiKnockback() {
		super(CheatKeys.ANTI_KNOCKBACK, CheatCategory.COMBAT, Materials.STICK, EmptyData::new, CheatDescription.VERIF);
	}

	@Check(name = "packet", description = "Packet velocity", conditions = { CheckConditions.SURVIVAL })
	public void onPacket(PacketSendEvent e) {
		if (!shouldProcessVelocityPacket(e.getPacket().getPacketType(), checkActive("packet"))
				|| !(e.getPacket() instanceof NPacketPlayOutEntityVelocity))
			return;
		NPacketPlayOutEntityVelocity packet = (NPacketPlayOutEntityVelocity) e.getPacket();
		int entId = packet.entityId;
		if (packet.vec == null) {
			return;
		}
		double velY = packet.vec.getY();

		Adapter ada = Adapter.getAdapter();
		if (!isUsableVelocityPacket(entId, velY)) {
			ada.debug(Debug.CHECK, "Ignoring invalid entity-velocity packet (entity=" + entId + ", velocityY=" + velY + ").");
			return;
		}

		String algo = getConfig().getString("checks.packet.algo");
		if (algo.equalsIgnoreCase("0"))
			return;

		// search for player
		for (Player p : ada.getOnlinePlayers()) {

			// found player
			if (p.isSameId(entId)) {
				VoltPlayer np = VoltPlayer.getVoltPlayer(p);
				if (!p.getGameMode().equals(GameMode.SURVIVAL) && !p.getGameMode().equals(GameMode.ADVENTURE))
					return;
				if (!p.isOnGround() || np.isOnLadders || p.isInsideVehicle() || p.isFlying() || p.isDead())
					return;
				ada.runSync(() -> checkPlayerForVectorPacketAntiKb(p, velY, algo));
				return;
			}
		}
	}

	static boolean shouldProcessVelocityPacket(PacketType packetType, boolean checkEnabled) {
		return checkEnabled && PacketType.Server.ENTITY_VELOCITY.equals(packetType);
	}

	static boolean isUsableVelocityPacket(int entityId, double velocityY) {
		// -1 is a valid vertical velocity; only the entity sentinel and malformed
		// floating-point values make this packet unusable for this check.
		return entityId != -1 && Double.isFinite(velocityY);
	}

	private void checkPlayerForVectorPacketAntiKb(Player p, double velY, String algo) {
		Adapter ada = Adapter.getAdapter();
		// don't check if there is a ceiling or anything that could block from taking kb
		if (hasAntiKbBypass(p)) {
			ada.debug(Debug.CHECK, "AntiKb detection: " + p.getName() + " has bypass.");
			return;
		}

		final int ticksToReact = 20; // one second at the normal 20 TPS
		// Never leave one repeating task alive forever if the expected velocity
		// state transition is not observed (disconnect, teleport, or adapter drift).

		if (velY < 5000) {
			// give client some time to react
			Scheduler.getInstance().runRepeating(new Consumer<ScheduledTask>() {
				public int iterations = 0;
				public double reachedY = 0 /* diff reached */, baseY = p.getLocation().getY();
				/*public Vector baseVector = p.getVelocity().clone();
				public Location basLoc = p.getLocation().clone();
				public boolean vectorChanged = false;*/

				@Override
				public void accept(ScheduledTask task) {
					if (!p.isOnline() || iterations >= MAX_OBSERVATION_TICKS) {
						task.cancel();
						return;
					}
					iterations++;
					Location loc = p.getLocation();
					if (loc.getY() - baseY > reachedY)
						reachedY = loc.getY() - baseY;
					/*
					This detection is in WIP. Why ?
					
					It's bad when people don't move. I think it can be usefull, but actually it's not
					 
					if (checkActive("vector")) {
						if (iterations <= 5) {
							double d = baseVector.distance(p.getVelocity());
							if (d != 0)
								vectorChanged = true;
							ada.debug("KB Distance: " + String.format("%.3f", d));
						} else if (loc.distance(basLoc) > (iterations * p.getWalkSpeed()) && p.getVelocity().length() > 0.09) {
							SourceAnticheatVolt.alertMod(ReportType.WARNING, p, AntiKnockback.this, UniversalUtils.parseInPorcent((vectorChanged ? 70 : 90) + iterations), "vector",
									"No changes " + iterations + " times. Vector: " + baseVector.toString() + ", velocity: " + p.getVelocity() + ", dis: " + loc.distance(basLoc) + ", ws: " + p.getWalkSpeed(),
									new CheatHover.Literal(
											"No direction changes during " + (((double) iterations) / 20) + " second"));
						} else
							ada.debug("Vector: " + String.format("%.3f", loc.distance(basLoc)) + ", " + (iterations * p.getWalkSpeed()));
					}*/
					if (iterations > ticksToReact && p.getVelocity().equals(p.getTheoricVelocity())) { // wait until the person take the kb
						// default algo : (0.00000008 * velY * velY) + (0.0001 * velY) - 0.0219
						double predictedY = new Expression(algo.replaceAll("velY", String.valueOf(velY)).replaceAll("reachedY", String.valueOf(reachedY))).calculate();
						double percentage = predictedY > 0.0D && Double.isFinite(predictedY) && Double.isFinite(reachedY)
							? Math.abs((reachedY - predictedY) / predictedY) * 100.0D : Double.NaN;
						if (Double.isFinite(percentage) && predictedY > reachedY && percentage > 50.0D) {
							SourceAnticheatVolt.alertMod(ReportType.WARNING, p, AntiKnockback.this,
								UniversalUtils.parseInPorcent(percentage), "packet",
								"ReachedY: " + reachedY + ", predictedY: " + predictedY + ", percentage: "
									+ percentage,
								new CheatHover.Literal("Reached Y too different from predicted Y"));
						} else if (Double.isFinite(percentage)) {
							ada.debug(Debug.CHECK, "AntiKb detection: prediction: " + predictedY + ", percentage: " + percentage
								+ ", reachedY: " + reachedY);
						} else {
							ada.debug(Debug.CHECK, "AntiKb detection skipped a non-finite or non-positive prediction.");
						}
						task.cancel();
					}
				}
			}, 1, 1);
		}
	}

	@Override
	public String makeVerificationSummary(VerifData data, VoltPlayer np) {
		DataCounter<Double> counter = data.getData(DISTANCE_DAMAGE);
		double av = counter.getAverage(), low = counter.getMin();
		String colorAverage = (av < 1 ? (av < 0.5 ? "&c" : "&6") : "&a");
		String colorLow = (low < 1 ? (low < 0.5 ? "&c" : "&6") : "&a");
		return ChatColor.color("&6Distance after damage: &7Average: " + colorAverage + String.format("%.2f", av)
				+ "&7, Lower: " + colorLow + String.format("%.2f", low) + " &7(In " + counter.getSize() + " hits)");
	}

	public static boolean hasAntiKbBypass(Player p) {
		// Netherite knockback resistance affects horizontal knockback, while this
		// legacy check evaluates vertical displacement. Armor must not disable it.
		return hasEnvironmentalBypass(isInWater(p.getLocation()), isInWeb(p.getLocation()), hasCeiling(p));
	}

	static boolean hasEnvironmentalBypass(boolean inWater, boolean inWeb, boolean hasCeiling) {
		return inWater || inWeb || hasCeiling;
	}

	public static boolean isInWater(Location loc) {
		return loc.getBlock().isLiquid() || loc.clone().add(0, -1, 0).getBlock().isLiquid()
				|| loc.clone().add(0, 1, 0).getBlock().isLiquid();
	}

	public static boolean isInWeb(Location loc) {
		return isInWebForLocation(loc) || isInWebForLocation(loc.clone().add(0, 1, 0));
	}

	private static boolean isInWebForLocation(Location loc) {
		double x = loc.getX() - loc.getBlockX(), z = loc.getZ() - loc.getBlockZ();

		if (isWeb(loc.getBlock()))
			return true;
		else if (x < 0.31 && isWeb(loc.getBlock().getRelative(BlockFace.WEST)))
			return true;
		else if (x > 0.69 && isWeb(loc.getBlock().getRelative(BlockFace.EAST)))
			return true;
		else if (z < 0.31 && isWeb(loc.getBlock().getRelative(BlockFace.NORTH)))
			return true;
		else if (z > 0.69 && isWeb(loc.getBlock().getRelative(BlockFace.SOUTH)))
			return true;
		else if (x > 0.71 && z < 0.3 && isWeb(loc.getBlock().getRelative(BlockFace.EAST).getRelative(BlockFace.NORTH)))
			return true;
		else if (x > 0.71 && z > 0.71 && isWeb(loc.getBlock().getRelative(BlockFace.EAST).getRelative(BlockFace.SOUTH)))
			return true;
		else if (x < 0.31 && z > 0.71 && isWeb(loc.getBlock().getRelative(BlockFace.WEST).getRelative(BlockFace.SOUTH)))
			return true;
		else if (x < 0.31 && z < 0.31 && isWeb(loc.getBlock().getRelative(BlockFace.WEST).getRelative(BlockFace.NORTH)))
			return true;
		return false;
	}

	private static boolean isWeb(Block b) {
		return b.getType().equals(Materials.WEB);
	}

	public static boolean hasCeiling(Player player) {
		return hasCeilingForLoc(player, player.getLocation().clone().add(0, 2, 0))/*
				|| hasCeilingForLoc(player, player.getLocation().clone().add(0, 1, 0))
				|| hasCeilingForLoc(player, player.getLocation())*/;
	}

	private static boolean hasCeilingForLoc(Player player, Location loc) {
		if (loc.getBlock().getType().isSolid())
			return true;
		double fractionX = getBlockFraction(loc.getX());
		double fractionZ = getBlockFraction(loc.getZ());
		if (fractionX > 0.66 && loc.getBlock().getRelative(BlockFace.EAST).getType().isSolid())
			return true;
		else if (fractionX < 0.34 && loc.getBlock().getRelative(BlockFace.WEST).getType().isSolid())
			return true;
		else if (fractionZ > 0.66 && loc.getBlock().getRelative(BlockFace.SOUTH).getType().isSolid())
			return true;
		else if (fractionZ < 0.34 && loc.getBlock().getRelative(BlockFace.NORTH).getType().isSolid())
			return true;
		return false;
	}

	static double getBlockFraction(double coordinate) {
		return coordinate - Math.floor(coordinate);
	}
}
