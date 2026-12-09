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
			if (cible == null) {
				Adapter.getAdapter().debug(Debug.CHECK, "Failed to find entity with ID " + useEntity.entityId + ", all: " + p.getWorld().getEntities());
				return;
			}
			Location cibleLocation = cible.getLocation();
			Location eyeLocation = p.getEyeLocation();
			Point eye = new Point(eyeLocation.getX(), eyeLocation.getY(), eyeLocation.getZ());
			Point closestHitboxPoint = cible.getBoundingBox().getNearestPoint(eye);
			double dis = eye.distance(closestHitboxPoint);
			Location loc = p.getLocation();
			//p.sendMessage(ChatColor.color("&7Reach: " + getColoredDistance(dis) + "&7, basic: " + getColoredDistance(getDistanceBasic(p, cible)) + "&7, head: " + getColoredDistance(getDistanceHead(p, cible)) + "&7, nearest: " + getColoredDistance(getDistanceNearest(p, cible))));
			recordData(p.getUniqueId(), HIT_DISTANCE, dis);
			Adapter.getAdapter().debug(Debug.CHECK, "Distance between " + p.getName() + " and " + cible.getName() + ": " + dis);
			double max = getConfig().getDouble("checks.reach-event.value", 3.2) + (p.getGameMode().equals(GameMode.CREATIVE) ? 1 : 0);
			if (dis > max) {
				if (Negativity.alertMod(ReportType.WARNING, p, this, parseInPorcent((dis - max) * 90), "reach-event",
						"Eye-to-hitbox distance: " + dis + ". Loc: " + loc + ", target: " + cibleLocation,
						hoverMsg("distance", "%name%", cible.getName(), "%distance%", String.format("%.2f", dis))) && isSetBack())
					e.setCancelled(true);
			}
		}
	}
	
	protected double getDistanceBasic(Player p, Entity et) {
		return p.getLocation().distance(et.getLocation());
	}
	
	protected double getDistanceHead(Player p, Entity et) {
		BoundingBox bb1 = p.getBoundingBox(), bb2 = et.getBoundingBox();
		return bb1.getAsHeadPoint().distance(bb2.getIntersectPoint(p));
	}
	
	protected double getDistanceNearest(Player p, Entity et) {
		BoundingBox bb1 = p.getBoundingBox(), bb2 = et.getBoundingBox();
		return bb1.getNearestPoint(bb2.getMid()).distance(bb2.getNearestPoint(bb2.getMid()));
	}

	private double getDistance(Location loc, Location other) {
		double width = 0.403125;
		double dx = Math.min(Math.abs(loc.getX() - (other.getX() - width)), Math.abs(loc.getX() - (other.getX() + width)));
		double dz = Math.min(Math.abs(loc.getZ() - (other.getZ() - width)), Math.abs(loc.getZ() - (other.getZ() + width)));
		return Math.sqrt(dx * dx + dz * dz);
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
