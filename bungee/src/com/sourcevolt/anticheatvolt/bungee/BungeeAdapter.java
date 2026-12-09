package com.sourcevolt.anticheatvolt.bungee;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.plugin.ExternalPlugin;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.bungee.impl.entity.BungeePlayer;
import com.sourcevolt.anticheatvolt.bungee.impl.plugin.BungeeExternalPlugin;
import com.sourcevolt.anticheatvolt.bungee.integrations.RedisSupport;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.Platform;
import com.sourcevolt.anticheatvolt.universal.ProxyAdapter;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccountManager;
import com.sourcevolt.anticheatvolt.universal.account.SimpleAccountManager;
import com.sourcevolt.anticheatvolt.universal.logger.JavaLoggerAdapter;
import com.sourcevolt.anticheatvolt.universal.logger.LoggerAdapter;
import com.sourcevolt.anticheatvolt.universal.translation.NegativityTranslationProviderFactory;
import com.sourcevolt.anticheatvolt.universal.translation.TranslationProviderFactory;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.api.plugin.PluginDescription;

public class BungeeAdapter extends ProxyAdapter {

	private Configuration config;
	private final Plugin pl;
	private final NegativityAccountManager accountManager = new SimpleAccountManager.Proxy();
	private final TranslationProviderFactory translationProviderFactory;
	private final LoggerAdapter logger;
	private final BungeeScheduler scheduler;

	public BungeeAdapter(Plugin pl) {
		this.pl = pl;
		this.config = UniversalUtils.loadConfig(new File(pl.getDataFolder(), "config.yml"), "config_bungee.yml");
		this.translationProviderFactory = new NegativityTranslationProviderFactory(pl.getDataFolder().toPath().resolve("lang"), "NegativityProxy", "CheatHover");
		this.logger = new JavaLoggerAdapter(pl.getLogger());
		this.scheduler = new BungeeScheduler(pl);
	}
	
	@Override
	public Platform getPlatformID() {
		return Platform.BUNGEE;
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
		Negativity.loadNegativity();
	}

	@Override
	public String getVersion() {
		return ProxyServer.getInstance().getVersion();
	}
	
	@Override
	public String getPluginVersion() {
		return pl.getDescription().getVersion();
	}

	@Override
	public void reloadConfig() {
		this.config = UniversalUtils.loadConfig(new File(pl.getDataFolder(), "config.yml"), "config_bungee.yml");
	}

	@Override
	public NegativityAccountManager getAccountManager() {
		return accountManager;
	}

	@Override
	public void runConsoleCommand(String cmd) {
		pl.getProxy().getPluginManager().dispatchCommand(pl.getProxy().getConsole(), cmd);
	}

	@Override
	public LoggerAdapter getLogger() {
		return logger;
	}

	@Override
	public List<UUID> getOnlinePlayersUUID() {
		List<UUID> list = new ArrayList<>();
		pl.getProxy().getPlayers().forEach((p) -> list.add(p.getUniqueId()));
		return list;
	}

	@Override
	public List<Player> getOnlinePlayers() {
		List<Player> list = new ArrayList<>();
		pl.getProxy().getPlayers().forEach((p) -> list.add(NegativityPlayer.getNegativityPlayer(p.getUniqueId(), () -> new BungeePlayer(p)).getPlayer()));
		return list;
	}

	@Override
	public @Nullable Player getPlayer(String name) {
		ProxiedPlayer pp = ProxyServer.getInstance().getPlayer(name);
		if (pp == null) {
			if(BungeeNegativity.isRedisBungee()) { // search for redis bungee player
				return RedisSupport.tryGetPlayer(name);
			}
			return null;
		}
		return NegativityPlayer.getNegativityPlayer(pp.getUniqueId(), () -> new BungeePlayer(pp)).getPlayer();
	}

	@Override
	public @Nullable Player getPlayer(UUID uuid) {
		ProxiedPlayer pp = ProxyServer.getInstance().getPlayer(uuid);
		if (pp == null) {
			if(BungeeNegativity.isRedisBungee()) { // search for redis bungee player
				return RedisSupport.tryGetPlayer(uuid);
			}
			return null;
		}
		return NegativityPlayer.getNegativityPlayer(uuid, () -> new BungeePlayer(pp)).getPlayer();
	}
	
	@Override
	public boolean hasPlugin(String name) {
		return pl.getProxy().getPluginManager().getPlugin(name) != null;
	}

	@Override
	public ExternalPlugin getPlugin(String name) {
		return new BungeeExternalPlugin(pl.getProxy().getPluginManager().getPlugin(name));
	}
	
	@Override
	public List<ExternalPlugin> getDependentPlugins() {
		return pl.getProxy().getPluginManager().getPlugins().stream()
				.filter(plugin -> {
					PluginDescription description = plugin.getDescription();
					return description.getDepends().contains("AnticheatVolt") || description.getSoftDepends().contains("AnticheatVolt")
						|| description.getDepends().contains("BungeeNegativity") || description.getSoftDepends().contains("BungeeNegativity");
				})
				.map(BungeeExternalPlugin::new)
				.collect(Collectors.toList());
	}
	
	@Override
	public void runSync(Runnable call) {
		this.pl.getProxy().getScheduler().schedule(pl, call, 0, TimeUnit.MILLISECONDS);
	}
	
	@Override
	public void registerNewIncomingChannel(String channel, BiConsumer<Player, byte[]> event) {
		BungeeListeners.channelListeners.put(channel, event);
	}
	
	@Override
	public void broadcastMessage(String message) {
		pl.getProxy().broadcast(new TextComponent(message));
	}
	
	@Override
	public List<String> getAllPlugins() {
		return pl.getProxy().getPluginManager().getPlugins().stream().map(Plugin::getDescription)
				.map(PluginDescription::getName).collect(Collectors.toList());
	}
	
	@Override
	public void sendMessageRunnableHover(Player p, String message, String hover, String command) {
		TextComponent text = new TextComponent(message);
		text.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(new ComponentBuilder(hover).create())));
		text.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
		((ProxiedPlayer) p.getDefault()).sendMessage(text);
	}
	
	@Override
	public Scheduler getScheduler() {
		return scheduler;
	}
}
