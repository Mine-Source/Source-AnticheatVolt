package com.sourcevolt.anticheatvolt.spigot;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.ItemRegistrar;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.packets.nms.VersionAdapter;
import com.sourcevolt.anticheatvolt.api.plugin.ExternalPlugin;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotOfflinePlayer;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotPlayer;
import com.sourcevolt.anticheatvolt.spigot.impl.inventory.SpigotInventory;
import com.sourcevolt.anticheatvolt.spigot.impl.item.SpigotItemBuilder;
import com.sourcevolt.anticheatvolt.spigot.impl.item.SpigotItemRegistrar;
import com.sourcevolt.anticheatvolt.spigot.impl.location.SpigotWorld;
import com.sourcevolt.anticheatvolt.spigot.impl.plugin.SpigotExternalPlugin;
import com.sourcevolt.anticheatvolt.spigot.nms.SpigotVersionAdapter;
import com.sourcevolt.anticheatvolt.spigot.scheduler.FoliaScheduler;
import com.sourcevolt.anticheatvolt.spigot.scheduler.SpigotScheduler;
import com.sourcevolt.anticheatvolt.spigot.utils.Utils;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Platform;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccountManager;
import com.sourcevolt.anticheatvolt.universal.account.SimpleAccountManager;
import com.sourcevolt.anticheatvolt.universal.logger.JavaLoggerAdapter;
import com.sourcevolt.anticheatvolt.universal.logger.LoggerAdapter;
import com.sourcevolt.anticheatvolt.universal.translation.NegativityTranslationProviderFactory;
import com.sourcevolt.anticheatvolt.universal.translation.TranslationProviderFactory;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class SpigotAdapter extends Adapter {

	private final JavaPlugin pl;
	private final NegativityAccountManager accountManager = new SimpleAccountManager.Server(SpigotNegativity::sendPluginMessage);
	private final TranslationProviderFactory translationProviderFactory;
	private final LoggerAdapter logger;
	private final SpigotItemRegistrar itemRegistrar;
	private final Scheduler scheduler;
	private String version;
	private Configuration config;

	public SpigotAdapter(JavaPlugin pl) {
		this.pl = pl;
		String REGEX = "MC: (\\d+\\.\\d+(\\.\\d+)?)";

		version = Utils.getInternalVersion();
		if(version.equalsIgnoreCase("")) {
	        try {
		        Matcher matcher = Pattern.compile(REGEX).matcher(Bukkit.getVersion());
	            if (matcher.find()) {
	                version = "v" + matcher.group(1).replace(".", "_");
	            }
	        } catch (IllegalArgumentException ignored){}
		}        
		this.config = UniversalUtils.loadConfig(new File(pl.getDataFolder(), "config.yml"), "config.yml");
		this.translationProviderFactory = new NegativityTranslationProviderFactory(
				pl.getDataFolder().toPath().resolve("lang"), "SourceAnticheatVolt", "CheatHover");
		this.logger = new JavaLoggerAdapter(pl.getLogger());
		this.itemRegistrar = new SpigotItemRegistrar();
		this.scheduler = SubPlatform.getSubPlatform().equals(SubPlatform.FOLIA) ? new FoliaScheduler(pl) : new SpigotScheduler(pl);
	}
	
	@Override
	public Platform getPlatformID() {
		return Platform.SPIGOT;
	}

	@Override
	public Configuration getConfig() {
		return config;
	}

	@Override
	public File getDataFolder() {
		return pl.getDataFolder();
	}

	@Override
	public TranslationProviderFactory getPlatformTranslationProviderFactory() {
		return this.translationProviderFactory;
	}

	@Override
	public void reload() {
		reloadConfig();
	}

	@Override
	public String getVersion() {
		/*String[] parts = Bukkit.getServer().getClass().getPackage().getName().replace(".", ",").split(",");
		if(parts.length > 3)
			return parts[3];*/
		return version;
	}
	
	@Override
	public String getPluginVersion() {
		return pl.getDescription().getVersion();
	}

	@Override
	public void reloadConfig() {
		this.config = UniversalUtils.loadConfig(new File(pl.getDataFolder(), "config.yml"), "config.yml");
	}

	@Override
	public NegativityAccountManager getAccountManager() {
		return accountManager;
	}

	@Override
	public void runConsoleCommand(String cmd) {
		getScheduler().run(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd));
	}

	@Override
	public List<UUID> getOnlinePlayersUUID() {
		return Utils.getOnlinePlayers().stream().map(org.bukkit.entity.Player::getUniqueId).collect(Collectors.toList());
	}

	@Override
	public List<Player> getOnlinePlayers() {
		List<Player> list = new ArrayList<>();
		for (org.bukkit.entity.Player temp : Utils.getOnlinePlayers())
			list.add(NegativityPlayer.getPlayer(temp.getUniqueId(), () -> new SpigotPlayer(temp)));
		return list;
	}

	@Override
	public LoggerAdapter getLogger() {
		return logger;
	}

	@Override
	public double getLastTPS() {
		double[] tps = getTPS();
		return tps[tps.length - 1];
	}

	@Override
	public double[] getTPS() {
		if(SpigotNegativity.getSubPlatform().equals(SubPlatform.CRAFTBUKKIT)) {
			return new double[] {20, 20, 20};
		} else {
			return SpigotVersionAdapter.getVersionAdapter().getTps();
		}
	}

	@Override
	public ItemRegistrar getItemRegistrar() {
		return itemRegistrar;
	}
	
	@Override
	public Inventory createInventory(String inventoryName, int size, NegativityHolder holder) {
		return new SpigotInventory(inventoryName, size, holder);
	}

	@Override
	public void sendMessageRunnableHover(Player p, String message, String hover, String command) {
		new ClickableText().addRunnableHoverEvent(message, hover, command).sendToPlayer((org.bukkit.entity.Player) p.getDefault());
	}

	@Override
	public ItemBuilder createItemBuilder(Material type) {
		return new SpigotItemBuilder(type);
	}
	
	@Override
	public ItemBuilder createItemBuilder(ItemStack item) {
		return new SpigotItemBuilder(item);
	}
	
	@Override
	public ItemBuilder createItemBuilder(String type) {
		return new SpigotItemBuilder(type);
	}
	
	@Override
	public ItemBuilder createSkullItemBuilder(Player owner) {
		return new SpigotItemBuilder(owner);
	}
	
	@Override
	public ItemBuilder createSkullItemBuilder(OfflinePlayer owner) {
		return new SpigotItemBuilder(owner);
	}

	@Override
	public @Nullable Player getPlayer(String name) {
		return SpigotEntityManager.getPlayer(Bukkit.getPlayer(name));
	}

	@Override
	public @Nullable Player getPlayer(UUID uuid) {
		return SpigotEntityManager.getPlayer(Bukkit.getPlayer(uuid));
	}

	@SuppressWarnings("deprecation")
	@Override
	public @Nullable OfflinePlayer getOfflinePlayer(String name) {
		Player online = getPlayer(name);
		if (online != null) {
			return online;
		}
		org.bukkit.OfflinePlayer p = Bukkit.getOfflinePlayer(name);
		if (p.hasPlayedBefore()) {
			return new SpigotOfflinePlayer(p);
		}
		return null;
	}
	
	@Override
	public @Nullable OfflinePlayer getOfflinePlayer(UUID uuid) {
		Player online = getPlayer(uuid);
		if (online != null) {
			return online;
		}
		org.bukkit.OfflinePlayer p = Bukkit.getOfflinePlayer(uuid);
		if (p.hasPlayedBefore()) {
			return new SpigotOfflinePlayer(p);
		}
		return null;
	}
	
	@Override
	public boolean hasPlugin(String name) {
		return Bukkit.getPluginManager().getPlugin(name) != null;
	}
	
	@Override
	public ExternalPlugin getPlugin(String name) {
		return Bukkit.getPluginManager().isPluginEnabled(name) ? new SpigotExternalPlugin(Bukkit.getPluginManager().getPlugin(name)) : null;
	}
	
	@Override
	public List<ExternalPlugin> getDependentPlugins() {
		return Arrays.stream(Bukkit.getPluginManager().getPlugins())
				.filter(plugin -> {
					PluginDescriptionFile description = plugin.getDescription();
					return description.getDepend().contains("AnticheatVolt") || description.getSoftDepend().contains("AnticheatVolt")
						|| description.getDepend().contains("Negativity") || description.getSoftDepend().contains("Negativity");
				})
				.map(SpigotExternalPlugin::new)
				.collect(Collectors.toList());
	}
	
	@Override
	public void runSync(Runnable call) {
		getScheduler().run(call);
	}
	
	@Override
	public Scheduler getScheduler() {
		return this.scheduler;
	}
	
	@Override
	public void registerNewIncomingChannel(String channel, BiConsumer<Player, byte[]> event) {
		pl.getServer().getMessenger().registerIncomingPluginChannel(pl, channel, (String ch, org.bukkit.entity.Player p, byte[] data) -> event.accept(SpigotEntityManager.getPlayer(p), data));
	}
	
	@Override
	public void broadcastMessage(String message) {
		Bukkit.broadcastMessage(message);
	}
	
	@Override
	public VersionAdapter<?> getVersionAdapter() {
		return SpigotVersionAdapter.getVersionAdapter();
	}
	
	@Override
	public List<String> getAllPlugins() {
		return Arrays.asList(pl.getServer().getPluginManager().getPlugins()).stream().map(Plugin::getName).collect(Collectors.toList());
	}
	
	@Override
	public World getServerWorld(Player p) {
		org.bukkit.World w = ((org.bukkit.entity.Player) p.getDefault()).getWorld();
		return World.getWorld(w.getName(), (a) -> new SpigotWorld(w));
	}
}
