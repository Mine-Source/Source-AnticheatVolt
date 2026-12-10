package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils.parseInPorcent;

import java.util.Arrays;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.GameMode;
import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.BoundingBox;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.maths.Point;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;
import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.ReachData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData.DataType;
import com.sourcevolt.anticheatvolt.universal.verif.data.DataCounter;
import com.sourcevolt.anticheatvolt.universal.verif.data.DoubleDataCounter;

public class Reach extends Cheat {

	public static final DataType<Double> HIT_DISTANCE = new DataType<Double>("hit_distance", "Hit Distance", () -> new DoubleDataCounter());
	private static final List<Material> IGNORED_TYPE = Arrays.asList(Materials.BOW, Materials.FISHING_ROD);

	public Reach() {
		super(CheatKeys.REACH, CheatCategory.COMBAT, Materials.STONE_AXE, ReachData::new, CheatDescription.VERIF);
	}

	@Check(name = "reach-event", description = "The reach", conditions = { CheckConditions.NO_THORNS, CheckConditions.NO_INSIDE_VEHICLE })
	public void onPacketReceive(PacketReceiveEvent e, NegativityPlayer np, ReachData data) {
		NPacket packet = e.getPacket();
		Player p = e.getPlayer();

		if (packet instanceof NPacketPlayInUseEntity) {
			NPacketPlayInUseEntity useEntity = (NPacketPlayInUseEntity) packet;
			if (!useEntity.action.equals(NPacketPlayInUseEntity.EnumEntityUseAction.ATTACK) || p.hasElytra())
				return;
			ItemStack inHand = p.getItemInHand();
			if (inHand != null && IGNORED_TYPE.contains(inHand.getType()))
				return;
			Entity cible = p.getWorld().getEntityById(useEntity.entityId).orElse(null);
			long rewindTimestamp = np.getPingedTimestampNanos();
			MovementHistory.Frame movement = np.movementHistory.atOrBefore(rewindTimestamp);
			WorldReplicationHistory.EntityChange historical = p.getWorld()
					.getEntityChangeAtOrBefore(useEntity.entityId, rewindTimestamp);
			if (historical != null && historical.removed) return;
			if (cible == null && historical == null) {
				Adapter.getAdapter().debug(Debug.CHECK, "Failed to find entity with ID " + useEntity.entityId + " in live or retained history.");
				return;
			}

			Location loc = p.getLocation();
			Location cibleLocation;
			double dis;
			String targetName;
			if (historical != null) {
				double eyeOffset = p.getEyeLocation().getY() - p.getLocation().getY();
				double eyeX = movement != null && movement.world.equals(historical.world) ? movement.x : p.getEyeLocation().getX();
				double eyeY = movement != null && movement.world.equals(historical.world) ? movement.y + eyeOffset : p.getEyeLocation().getY();
				double eyeZ = movement != null && movement.world.equals(historical.world) ? movement.z : p.getEyeLocation().getZ();
				dis = distanceToBox(eyeX, eyeY, eyeZ, historical);
				cibleLocation = new Location(p.getWorld(), historical.x, historical.y, historical.z);
				targetName = cible != null ? cible.getName() : historical.type;
				if (movement != null && movement.world.equals(historical.world)) {
					loc = new Location(p.getWorld(), movement.x, movement.y, movement.z, movement.yaw, movement.pitch);
				}
			} else {
				cibleLocation = cible.getLocation();
				dis = getDistanceNearest(p, cible);
				targetName = cible.getName();
			}
			recordData(p.getUniqueId(), HIT_DISTANCE, dis);
			Adapter.getAdapter().debug(Debug.CHECK, "Distance between " + p.getName() + " and " + targetName + ": " + dis);
			double max = getConfig().getDouble("checks.reach-event.value", 3.2) + (p.getGameMode().equals(GameMode.CREATIVE) ? 1 : 0);
			if (dis > max) {
				if (Negativity.alertMod(ReportType.WARNING, p, this, parseInPorcent((dis - max) * 90), "reach-event",
						"Rewound eye-to-hitbox distance: " + dis + ". Player: " + loc + ", target: " + cibleLocation
							+ ", rewindNanos: " + rewindTimestamp,
						hoverMsg("distance", "%name%", targetName, "%distance%", String.format("%.2f", dis))) && isSetBack())
					e.setCancelled(true);
			}
		}
	}
	
	private static double distanceToBox(double x, double y, double z, WorldReplicationHistory.EntityChange box) {
		double nearestX = Math.max(box.minX, Math.min(x, box.maxX));
		double nearestY = Math.max(box.minY, Math.min(y, box.maxY));
		double nearestZ = Math.max(box.minZ, Math.min(z, box.maxZ));
		double dx = x - nearestX, dy = y - nearestY, dz = z - nearestZ;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	protected double getDistanceBasic(Player p, Entity et) {
		return p.getLocation().distance(et.getLocation());
	}
	
	protected double getDistanceHead(Player p, Entity et) {
		BoundingBox bb1 = p.getBoundingBox(), bb2 = et.getBoundingBox();
		return bb1.getAsHeadPoint().distance(bb2.getIntersectPoint(p));
	}
	
	protected double getDistanceNearest(Player p, Entity et) {
		Location eyeLocation = p.getEyeLocation();
		Point eye = new Point(eyeLocation.getX(), eyeLocation.getY(), eyeLocation.getZ());
		return eye.distance(et.getBoundingBox().getNearestPoint(eye));
	}


	@Override
	public String makeVerificationSummary(VerifData data, NegativityPlayer np) {
		DataCounter<Double> counters = data.getData(HIT_DISTANCE);
		return ChatColor.color(
				"Hit distance (Sum/Min/Max) : " + getColoredDistance(counters.getAverage()) + "/" + getColoredDistance(counters.getMin()) + "/" + getColoredDistance(counters.getMax()));
	}

	private String getColoredDistance(double dis) {
		return (dis > 3 ? (dis > 4 ? "&c" : "&6") : "&a") + String.format("%.3f", dis) + "&r";
	}
}
