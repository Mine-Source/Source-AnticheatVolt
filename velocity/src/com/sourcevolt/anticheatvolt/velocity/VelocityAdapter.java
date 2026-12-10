package com.sourcevolt.anticheatvolt.velocity;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.plugin.ExternalPlugin;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.Platform;
import com.sourcevolt.anticheatvolt.universal.ProxyAdapter;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccountManager;
import com.sourcevolt.anticheatvolt.universal.account.SimpleAccountManager;
import com.sourcevolt.anticheatvolt.universal.logger.LoggerAdapter;
import com.sourcevolt.anticheatvolt.universal.translation.VoltTranslationProviderFactory;
import com.sourcevolt.anticheatvolt.universal.translation.TranslationProviderFactory;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.velocity.impl.entity.VelocityPlayer;
import com.sourcevolt.anticheatvolt.velocity.impl.plugin.VelocityExternalPlugin;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.PluginDescription;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;

public class VelocityAdapter extends ProxyAdapter {

	private final VoltAccountManager accountManager = new SimpleAccountManager.Proxy();
	private final TranslationProviderFactory translationProviderFactory;
	private final LoggerAdapter logger;
	private final VelocityVolt pl;
	private final VelocityScheduler scheduler;
	private Configuration config;

	public VelocityAdapter(VelocityVolt pl) {
		this.pl = pl;
		this.translationProviderFactory = new VoltTranslationProviderFactory(pl.getDataFolder().toPath().resolve("lang"), "SourceAnticheatVoltProxy", "CheatHover");
		this.logger = new Slf4jLoggerAdapter(pl.getLogger());
		this.scheduler = new VelocityScheduler(pl);
		this.config = null; // Loaded only after this adapter is installed globally.
	}

	@Override
	public Platform getPlatformID() {
		return Platform.VELOCITY;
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
	public LoggerAdapter getLogger() {
		return logger;
	}

	@Override
	public TranslationProviderFactory getPlatformTranslationProviderFactory() {
		return this.translationProviderFactory;
	}

	@Override
	public void reload() {
		reloadConfig();
		SourceAnticheatVolt.loadSourceAnticheatVolt();
	}

	@Override
	public String getVersion() {
		return pl.getServer().getVersion().getVersion();
	}

	@Override
	public String getPluginVersion() {
		return pl.getContainer().getDescription().getVersion().orElse("unknown");
	}

	@Override
	public void reloadConfig() {
		config = UniversalUtils.loadConfig(new File(pl.getDataFolder(), "config.yml"), "config_velocity.yml");
	}

	@Override
	public VoltAccountManager getAccountManager() {
		return accountManager;
	}

	@Override
	public void runConsoleCommand(String cmd) {
		pl.getServer().getCommandManager().executeAsync(pl.getServer().getConsoleCommandSource(), cmd).join();
	}

	@Override
	public List<UUID> getOnlinePlayersUUID() {
		List<UUID> list = new ArrayList<>();
		pl.getServer().getAllPlayers().forEach((p) -> list.add(p.getUniqueId()));
		return list;
	}

	@Override
	public List<Player> getOnlinePlayers() {
		List<Player> list = new ArrayList<>();
		pl.getServer().getAllPlayers().forEach((p) -> list.add(VoltPlayer.getVoltPlayer(p.getUniqueId(), () -> new VelocityPlayer(p)).getPlayer()));
		return list;
	}

	@Override
	public @Nullable Player getPlayer(String name) {
		return pl.getServer().getPlayer(name).map(player -> VoltPlayer.getVoltPlayer(player.getUniqueId(), () -> new VelocityPlayer(player)).getPlayer()).orElse(null);
	}

	@Override
	public @Nullable Player getPlayer(UUID uuid) {
		return pl.getServer().getPlayer(uuid).map(player -> VoltPlayer.getVoltPlayer(uuid, () -> new VelocityPlayer(player)).getPlayer()).orElse(null);
	}

	@Override
	public boolean hasPlugin(String name) {
		return pl.getServer().getPluginManager().isLoaded(name.toLowerCase(Locale.ROOT));
	}

	@Override
	public ExternalPlugin getPlugin(String name) {
		return new VelocityExternalPlugin(pl.getServer().getPluginManager().getPlugin(name.toLowerCase(Locale.ROOT)).orElse(null));
	}

	@Override
	public List<ExternalPlugin> getDependentPlugins() {
		return pl.getServer().getPluginManager().getPlugins().stream().filter(plugin -> plugin.getDescription().getDependency("sourceanticheatvolt").isPresent()).map(VelocityExternalPlugin::new)
				.collect(Collectors.toList());
	}

	@Override
	public void runSync(Runnable call) {
		pl.getServer().getScheduler().buildTask(pl, call).schedule();
	}

	@Override
	public void registerNewIncomingChannel(String channel, BiConsumer<Player, byte[]> event) {
		VelocityListeners.channelListeners.put(channel, event);
	}

	@Override
	public void broadcastMessage(String message) {
		TextComponent text = Component.text(message);
		pl.getServer().getAllPlayers().forEach((p) -> p.sendMessage(text));
	}

	@Override
	public List<String> getAllPlugins() {
		return VelocityVolt.getInstance().getServer().getPluginManager().getPlugins().stream().map(PluginContainer::getDescription).map(PluginDescription::getId)
				.collect(Collectors.toList());
	}

	@Override
	public void sendMessageRunnableHover(Player p, String message, String hover, String command) {
		com.velocitypowered.api.proxy.Player vp = (com.velocitypowered.api.proxy.Player) p.getDefault();
		vp.sendMessage(Component.text(message).clickEvent(ClickEvent.runCommand(command)).hoverEvent(HoverEvent.showText(Component.text(hover))));
	}

	@Override
	public Scheduler getScheduler() {
		return scheduler;
	}
}
