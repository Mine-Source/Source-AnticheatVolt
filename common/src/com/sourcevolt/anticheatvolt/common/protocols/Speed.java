package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketPreReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.SpeedData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class Speed extends Cheat implements Listeners {

	public Speed() {
		super(CheatKeys.SPEED, CheatCategory.MOVEMENT, Materials.BEACON, SpeedData::new, CheatDescription.NO_FIGHT);
	}

	@Check(name = "distance-jumping", description = "Distance when jumping", conditions = { CheckConditions.NO_USE_TRIDENT, CheckConditions.SURVIVAL, CheckConditions.NO_ICE_AROUND,
			CheckConditions.NO_ALLOW_FLY })
	public void onDistanceJumping(PlayerMoveEvent e, VoltPlayer np, SpeedData data) {
		Player p = e.getPlayer();
		Location from = e.getFrom(), to = e.getTo();
		double amplifierSpeed = p.getPotionEffect(PotionEffectType.SPEED).orElseGet(() -> new PotionEffect(PotionEffectType.SPEED, 0, 0)).getAmplifier();
		double y = to.toVector().clone().setY(0).distance(from.toVector().clone().setY(0)), velLen = p.getVelocity().length();
		boolean onGround = p.isOnGround();
		if (!onGround && (y - (amplifierSpeed / 10) - (velLen > 0.45 ? velLen : 0)) >= 0.85D && p.getTheoricVelocity().length() < 0.85D && p.getVelocity().length() < 0.4 && Math.abs(p.getVelocity().getY()) < 0.4) {
			data.distanceJumpingBuffer += 0.44;
			if (data.distanceJumpingBuffer >= 0.9) {
				SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(y * 190), "distance-jumping",
						"Buffer: " + data.distanceJumpingBuffer + ", WS: " + p.getWalkSpeed() + ", fd: " + p.getFallDistance() + ", from/to: " + String.format("%.10f", y) + ", ySpeed: "
								+ String.format("%.10f", y - (amplifierSpeed / 10) - (velLen > 0.5 ? velLen : 0)) + ", vel: " + p.getVelocity() + ", thvel: " + p.getTheoricVelocity(),
						hoverMsg("distance_jumping", "%distance%", String.format("%.4f", y)));
			}
		} else
			data.reduceDistanceJumpingBuffer(0.3);
	}

	@Check(name = "same-diff", description = "Check for sustained identical airborne Y deltas", conditions = {
			CheckConditions.NO_ELYTRA, CheckConditions.NO_USE_TRIDENT, CheckConditions.SURVIVAL,
			CheckConditions.NO_USE_ELEVATOR, CheckConditions.NO_INSIDE_VEHICLE,
			CheckConditions.NO_LIQUID_AROUND, CheckConditions.NO_CLIMB_BLOCK, CheckConditions.NO_ALLOW_FLY })
	public void onMove(PlayerMoveEvent e, VoltPlayer np, SpeedData data) {
		Player p = e.getPlayer();
		if (e.isCancelled()) {
			data.sameDiffWindow.reset();
			return;
		}
		Location from = e.getFrom(), to = e.getTo();
		double difference = to.getY() - from.getY();
		int streak = data.sameDiffWindow.record(difference, p.isOnGround(), p.getWorld().getName());
		data.sameDiffY = difference;
		// One repeated quantized delta is common in legitimate movement. Require
		// five consecutive airborne samples with the same magnitude before alerting.
		if (streak >= 4) {
			boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this,
					Math.min(100, 90 + streak), "same-diff",
					"Repeated airborne Y delta: " + difference + ", streak: " + streak);
			if (mayCancel && isSetBack()) e.setCancelled(true);
			data.sameDiffWindow.reset();
		}
	}

	/*
	 * @Check(name = "walk-speed", description = "Check the walk speed", conditions
	 * = { CheckConditions.NO_FIGHT, CheckConditions.SURVIVAL,
	 * CheckConditions.NO_ICE_AROUND, CheckConditions.NO_ELYTRA,
	 * CheckConditions.NO_FLY, CheckConditions.NO_USE_TRIDENT })
	 */
	public void onWalkSpeed(PacketReceiveEvent e, VoltPlayer np, SpeedData data) {
		if (!e.getPacket().getPacketType().isFlyingPacket()
				|| !(e.getPacket() instanceof NPacketPlayInFlying))
			return;
		NPacketPlayInFlying flying = (NPacketPlayInFlying) e.getPacket();
		if (!flying.hasPos)
			return;
		Player p = e.getPlayer();

		Location blockLoc = flying.getLocation(p.getWorld());
		double deltaXZ = blockLoc.distanceXZ(p.getLocation());

		if (deltaXZ == 0 /* || !p.isOnGround() */) {
			data.deltaXZ = deltaXZ;
			data.reduceWalkSpeedBuffer(1);
			return;
		}

		blockLoc.setY(p.getBoundingBox().getMinY() - 1);
		Block block = blockLoc.getBlock();

		double friction = 0.91f, moveFactor = 0.026f;
		if (p.isOnGround()) {
			friction *= block.getFriction();

			moveFactor = p.getWalkSpeed();
			if (p.hasPotionEffect(PotionEffectType.SPEED))
				moveFactor += data.getSpeedModifier() - 1;
			moveFactor += (moveFactor * 0.3F);
			moveFactor *= (0.16277136F / (friction * friction * friction));

			if (!flying.isGround && (np.delta.getY() > 0 || np.blockAbove > 0)) {
				moveFactor += 0.2;
				friction = 1F;
			}
		} else {
			if (p.hasPotionEffect(PotionEffectType.SPEED))
				moveFactor *= data.getSpeedModifier();
			// return;
		}

		double predicted = data.deltaXZ * friction;

		double difference = deltaXZ - predicted - moveFactor;

		if (difference > 1.0E-6) { // actually seems to false when on air
			if (++data.walkSpeedBuffer > getConfig().getInt("checks.walk-speed.buffer", 3)) {
				SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(data.walkSpeedBuffer * 20), "walk-speed",
						String.format("%.4f", deltaXZ) + ", last deltaXZ: " + String.format("%.4f", data.deltaXZ) + ", predict: " + String.format("%.4f", predicted) + ", factor: "
								+ String.format("%.4f", moveFactor) + ", final diff: " + String.format("%.6f", Math.abs(difference)) + " > buffer: " + data.walkSpeedBuffer + ", ws: "
								+ String.format("%.2f", p.getWalkSpeed()));

				data.walkSpeedBuffer *= 0.7;
			}
		} else {
			data.reduceWalkSpeedBuffer(p.isOnGround() ? 0.5 : 0.8);
			/*
			 * p.sendMessage(String.format("%.4f", deltaXZ) + ", predict: " +
			 * String.format("%.4f", predicted) + ", factor: " + String.format("%.4f",
			 * moveFactor) + ", diff: " + String.format("%.6f", Math.abs(difference)) +
			 * ", buffer: " + data.walkSpeedBuffer);
			 */
		}
		data.deltaXZ = deltaXZ;
	}

	@Check(name = "high-speed", description = "Distance with high speed", conditions = { CheckConditions.NO_USE_JUMP_BOOST, CheckConditions.NO_USE_SLIME, CheckConditions.SURVIVAL,
			CheckConditions.NO_SWIM })
	public void onHighSpeed(PlayerMoveEvent e, SpeedData data) {
		Player p = e.getPlayer();
		Location from = e.getFrom(), to = e.getTo();
		Location loc = p.getLocation().clone();
		Block under = loc.clone().sub(0, 1, 0).getBlock();
		double distance = from.distance(to);
		double y = to.toVector().clone().setY(0).distance(from.toVector().clone().setY(0));
		boolean onGround = p.isOnGround();
		if (!onGround && y < 0.85D && !under.getType().getId().contains("STEP") && !under.getType().getId().contains("VOID")
				&& !(under.getType().getId().contains("WATER") || under.isWaterLogged() || under.isLiquid()) && p.getVelocity().length() < 1.5) {
			Location toHigh = to.clone();
			toHigh.setY(from.getY());
			double yy = toHigh.distance(from);
			if ((distance - Math.abs(p.getVelocity().getY() * 0.95)) > 0.45 && (distance > (yy * 2)) && p.getFallDistance() < 1) {
				if (++data.highSpeedAmount > 4)
					SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(86 + data.highSpeedAmount), "high-speed", "HighSpeed - Under: " + under.getType().getId()
							+ ", Speed: " + distance + ", nb: " + data.highSpeedAmount + ", FD: " + p.getFallDistance() + ", y: " + yy + ", vel " + p.getVelocity());
			} else
				data.highSpeedAmount = 0;
		}
	}

	@Check(name = "distance-vehicle", description = "Check for same Y movement", conditions = { CheckConditions.NO_ELYTRA, CheckConditions.NO_USE_TRIDENT, CheckConditions.INSIDE_VEHICLE,
			CheckConditions.NO_ICE_AROUND })
	public void onMoveWithVehicle(PacketPreReceiveEvent e, VoltPlayer np, SpeedData data) {
		Player p = e.getPlayer();
		if(!e.getPacket().getPacketType().equals(PacketType.Client.STEER_VEHICLE))
			return;
		Entity vehicle = p.getVehicle();
		Location fromVec = data.locVehicle == null ? vehicle.getLocation() : data.locVehicle, toVec = vehicle.getLocation();
		double diff = fromVec.distanceXZ(toVec);
		double max, veryHigh;
		switch (vehicle.getType()) {
		case PIG:
			max = 0.14;
			veryHigh = 0.25;
			break;
		case HORSE:
			max = 1.2;
			veryHigh = 1.6;
			break;
		default:
			return; // don't support this entity
		}
		if(diff > max) {
			boolean cancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(60 + (diff - max) * 50), "distance-vehicle", "Diff: " + diff + ", max: " + max + ", vehicle: " + vehicle, null, (veryHigh < diff ? 10 : 1));
			if(cancel && isSetBack())
				e.setCancelled(true);
		}
		
		data.locVehicle = toVec;
	}
	
	@EventListener
	public void onEntityDismount(EntityDismountEvent e) {
		if(e.getEntity() instanceof Player) {
			VoltPlayer.getVoltPlayer((Player) e.getEntity()).<SpeedData>getCheckData(this).locVehicle = null;
		}
	}
}
