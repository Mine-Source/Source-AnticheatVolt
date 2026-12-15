package com.sourcevolt.anticheatvolt.spigot.nms;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.SkullMeta;

import com.sourcevolt.anticheatvolt.api.entity.BoundingBox;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketContent;
import com.sourcevolt.anticheatvolt.api.packets.PacketContent.ContentModifier;
import com.sourcevolt.anticheatvolt.api.packets.nms.VersionAdapter;
import com.sourcevolt.anticheatvolt.api.packets.nms.channels.AbstractChannel;
import com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty.NettyChannel;
import com.sourcevolt.anticheatvolt.spigot.utils.PacketUtils;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.utils.ReflectionUtils;

import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;

public abstract class SpigotVersionAdapter extends VersionAdapter<Player> {

	protected Method getPlayerHandle, getEntityLookup, getBukkitEntity;
	protected Field recentTpsField, tpsField, playerConnectionField;
	protected Field minX, minY, minZ, maxX, maxY, maxZ, entityLookup, boundingBoxField;
	protected Object dedicatedServer;

	public SpigotVersionAdapter(int protocolVersion) {
		this.version = Version.getVersionByProtocolID(protocolVersion);
		try {
			dedicatedServer = PacketUtils.getDedicatedServer();

			Class<?> mcServer = PacketUtils.getNmsClass("MinecraftServer", "server.");
			recentTpsField = ReflectionUtils.getFirstFieldFounded(mcServer, "recentTps", "tps");
			// Paper's recentTps field is private; make it accessible once here instead of
			// paying for an IllegalAccessException and stack trace on every TPS read.
			recentTpsField.setAccessible(true);
			tpsField = mcServer.getDeclaredField(getTpsFieldName());
			tpsField.setAccessible(true);

			getPlayerHandle = PacketUtils.getObcClass("entity.CraftPlayer").getDeclaredMethod("getHandle");

			Class<?> entityPlayerClass = PacketUtils.getNmsClass(version.isNewerOrEquals(Version.V1_21_11) ? "ServerPlayer" : "EntityPlayer", "server.level.");
			if(version.isNewerOrEquals(Version.V1_21_3)) {
				playerConnectionField = PacketUtils.getNmsClass("ServerPlayer", "server.level.").getDeclaredField("connection");
			} else if (version.isNewerOrEquals(Version.V1_20))
				playerConnectionField = entityPlayerClass.getDeclaredField("c");
			else if (version.isNewerOrEquals(Version.V1_17))
				playerConnectionField = entityPlayerClass.getDeclaredField("b");
			else
				playerConnectionField = entityPlayerClass.getDeclaredField("playerConnection");
			Class<?> bbClass = PacketUtils.getNmsClass(version.isNewerOrEquals(Version.V1_21_11) ? "AABB" : "AxisAlignedBB", "world.phys.");
			Class<?> nmsEntityClass = PacketUtils.getNmsClass("Entity", "world.entity.");
			boundingBoxField = ReflectionUtils.getFirstFieldWith(nmsEntityClass, bbClass);

			if (version.isNewerOrEquals(Version.V1_13) && hasMinField(bbClass)) {
				minX = bbClass.getDeclaredField("minX");
				minY = bbClass.getDeclaredField("minY");
				minZ = bbClass.getDeclaredField("minZ");

				maxX = bbClass.getDeclaredField("maxX");
				maxY = bbClass.getDeclaredField("maxY");
				maxZ = bbClass.getDeclaredField("maxZ");
			} else {
				minX = bbClass.getDeclaredField("a");
				minY = bbClass.getDeclaredField("b");
				minZ = bbClass.getDeclaredField("c");

				maxX = bbClass.getDeclaredField("d");
				maxY = bbClass.getDeclaredField("e");
				maxZ = bbClass.getDeclaredField("f");
			}
			this.getBukkitEntity = nmsEntityClass.getDeclaredMethod("getBukkitEntity");

			if (version.isNewerOrEquals(Version.V1_17)) {
				Class<?> worldServer = PacketUtils.getNmsClass(version.isNewerOrEquals(Version.V1_21_11) ? "ServerLevel" : "WorldServer", "server.level.");

				try {
					getEntityLookup = worldServer.getDeclaredMethod("getEntityLookup");
				} catch (NoSuchMethodException e) { // method not present
					Class<?> persistentEntitySectionClass = PacketUtils.getNmsClass("PersistentEntitySectionManager", "world.level.entity.");
					entityLookup = ReflectionUtils.getFirstFieldWith(worldServer, persistentEntitySectionClass);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private boolean hasMinField(Class<?> bbClass) {
		for (Field f : bbClass.getDeclaredFields())
			if (f.getName().equalsIgnoreCase("minX"))
				return true;
		return false;
	}

	public double getAverageTps() {
		try {
			Object tps = tpsField.get(dedicatedServer);
			if (tps instanceof long[]) {
				long[] samples = (long[]) tps;
				if (samples.length == 0) {
					return 20_000_000D;
				}
				double total = 0D;
				for (long sample : samples) {
					if (sample < 0L) {
						return 20_000_000D;
					}
					total += sample;
				}
				return total / samples.length;
			}
			if (tps instanceof double[]) {
				double[] samples = (double[]) tps;
				if (samples.length == 0) {
					return 20_000_000D;
				}
				double total = 0D;
				for (double sample : samples) {
					if (!Double.isFinite(sample) || sample < 0D) {
						return 20_000_000D;
					}
					total += sample;
				}
				return total / samples.length;
			}
		} catch (Exception e) {
			// TPS is advisory; an unavailable server metric must not break checks.
			return 20_000_000D;
		}
		return 20_000_000D;
	}

	public abstract String getTpsFieldName();

	public List<Player> getOnlinePlayers() {
		return new ArrayList<>(Bukkit.getOnlinePlayers());
	}

	public int getPlayerPing(Player player) {
		// The supported Paper baseline exposes ping directly on the Bukkit API.
		// Reflecting getDeclaredMethod on CraftPlayer fails when the method is
		// inherited, creating an IllegalAccess/NoSuchMethod exception (and a full
		// stack trace) on hot ping/reach paths. Keep the legacy reflective branch
		// only for adapters that actually target pre-1.17 servers.
		if (version.isNewerOrEquals(Version.V1_17)) {
			return player.getPing();
		}
		try {
			return PacketUtils.getNmsClass("EntityPlayer", "server.level.")
					.getDeclaredField("ping").getInt(getPlayerHandle.invoke(player));
		} catch (Exception e) {
			return 0;
		}
	}

	@Override
	public double getLastTps() {
		try {
			Object value = recentTpsField.get(dedicatedServer);
			if (value instanceof double[]) {
				double[] samples = (double[]) value;
				if (samples.length >= 3 && Double.isFinite(samples[2])) {
					return samples[2];
				}
			}
		} catch (Exception ignored) {
			// Fall through to a neutral TPS sample when Paper's metric is unavailable.
		}
		return 20D;
	}

	public double[] getTps() {
		try {
			Object value = recentTpsField.get(dedicatedServer);
			if (value instanceof double[]) {
				double[] samples = (double[]) value;
				if (samples.length >= 3
						&& Double.isFinite(samples[0])
						&& Double.isFinite(samples[1])
						&& Double.isFinite(samples[2])) {
					return new double[] { samples[0], samples[1], samples[2] };
				}
			}
		} catch (Exception ignored) {
			// Fall through to a neutral TPS sample when Paper's metric is unavailable.
		}
		return new double[] { 20D, 20D, 20D };
	}

	public Object getPlayerConnection(Player p) {
		try {
			return playerConnectionField.get(PacketUtils.getEntityPlayer(p));
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public Object getNetworkManager(Player p) {
		try {
			Object playerConnection = getPlayerConnection(p);
			return new PacketContent(playerConnection).getSpecificModifier(PacketUtils.getNmsClass(version.isNewerOrEquals(Version.V1_21_11) ? "Connection" : "NetworkManager", "network.")).readSafely(0);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public Channel getChannel(Player p) {
		try {
			PacketContent packet = new PacketContent(getNetworkManager(p));
			if (version.equals(Version.V1_17)) {
				ContentModifier<Object> all = packet.getAllObjects();
				if (all.has("k"))
					return (Channel) all.read("k");
			} else if (version.equals(Version.V1_16)) {
				ContentModifier<Object> all = packet.getAllObjects();
				if (all.has("channel"))
					return (Channel) all.read("channel");
			}
			return packet.getSpecificModifier(Channel.class).readSafely(0);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@Override
	public AbstractChannel getPlayerChannel(Player p) {
		return new NettyChannel(getChannel(p));
	}

	public List<ChannelFuture> getFuturChannel() {
		try {
			Object co = ReflectionUtils.getFirstWith(dedicatedServer, PacketUtils.getNmsClass("MinecraftServer", "server."), PacketUtils.getNmsClass("ServerConnection", "server.network."));
			if (Version.getVersion().isNewerOrEquals(Version.V1_17)) {
				return (List<ChannelFuture>) ReflectionUtils.getPrivateField(co, "f");
			} else {
				try {
					return (List<ChannelFuture>) ReflectionUtils.getPrivateField(co, "g");
				} catch (NoSuchFieldException e) {
					return (List<ChannelFuture>) ReflectionUtils.getPrivateField(co, "listeningChannels");
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			return new ArrayList<>();
		}
	}

	public BoundingBox getBoundingBox(Entity et) {
		try {
			Object ep = PacketUtils.getNMSEntity(et);
			Object bb = boundingBoxField.get(ep);

			double minX = this.minX.getDouble(bb);
			double minY = this.minY.getDouble(bb);
			double minZ = this.minZ.getDouble(bb);

			double maxX = this.maxX.getDouble(bb);
			double maxY = this.maxY.getDouble(bb);
			double maxZ = this.maxZ.getDouble(bb);

			return new BoundingBox(minX, minY, minZ, maxX, maxY, maxZ);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	public org.bukkit.inventory.ItemStack createSkull(OfflinePlayer owner) { // method used by old versions
		// should be "PLAYER_HEAD" and nothing else.
		// can't use direct material else we will have running issue on old versions
		org.bukkit.inventory.ItemStack itemStack = new org.bukkit.inventory.ItemStack((org.bukkit.Material) Materials.PLAYER_HEAD.getDefault());
		SkullMeta skullmeta = (SkullMeta) (itemStack.hasItemMeta() ? itemStack.getItemMeta() : Bukkit.getItemFactory().getItemMeta(itemStack.getType()));
		skullmeta.setOwningPlayer(owner); // warn: this method seems to exist since 1.12.1
		return itemStack;
	}

	public List<Entity> getEntities(World w) {
		try {
			if (!version.isNewerOrEquals(Version.V1_17))
				return w.getEntities();
			List<Entity> entities = new ArrayList<>();
			Object worldServer = PacketUtils.getWorldServer(w);
			Object lookup;
			if (getEntityLookup != null)
				lookup = getEntityLookup.invoke(worldServer);
			else {
				Object persistentEntityManager = entityLookup.get(worldServer);
				lookup = persistentEntityManager.getClass().getDeclaredMethod("d").invoke(persistentEntityManager);
			}
			((Iterable<?>) lookup.getClass().getDeclaredMethod("a").invoke(lookup)).forEach(e -> {
				if (e != null) {
					try {
						Object craftEntity = getBukkitEntity.invoke(e);
						if (craftEntity != null && craftEntity instanceof Entity && ((Entity) craftEntity).isValid())
							entities.add((Entity) craftEntity);
					} catch (Exception exc) {
						exc.printStackTrace();
					}
				}
			});
			return entities;
		} catch (Exception e) { // shitty spigot -> entities not loaded yet
			return new ArrayList<>();
		}
	}

	private static SpigotVersionAdapter instance;

	public static SpigotVersionAdapter getVersionAdapter() {
		if (instance == null) {
			switch (Adapter.getAdapter().getVersion()) {
			case "v1_20_6": // 1.20.6 or upper
			case "v1_21":
			case "v1_21_1":
			case "v1_21_3":
			case "v1_21_4":
			case "v1_21_5":
			case "v1_21_6":
			case "v1_21_7":
			case "v1_21_8":
			case "v1_21_10":
			case "v1_21_11": // all of them seems to have almost same options/config
				return instance = new Spigot_1_21_R1();
			default:
				return instance = new Spigot_UnknowVersion(Adapter.getAdapter().getVersion());
			}
		}
		return instance;
	}
}
