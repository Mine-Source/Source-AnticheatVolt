package com.sourcevolt.anticheatvolt.spigot;

import java.io.File;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;

import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;
import com.sourcevolt.anticheatvolt.spigot.listeners.BlockListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.ChannelListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.CommandsListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.ElytraListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.EntityListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.InventoryListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.PacketListeners;
import com.sourcevolt.anticheatvolt.spigot.listeners.PlayersListeners;
import com.sourcevolt.anticheatvolt.spigot.movement.PaperMovementHistorySampler;
import com.sourcevolt.anticheatvolt.spigot.nms.SpigotVersionAdapter;
import com.sourcevolt.anticheatvolt.spigot.utils.Utils;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.database.Database;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.PluginMessageSecurity;
import com.sourcevolt.anticheatvolt.universal.storage.account.VoltAccountStorage;
import com.sourcevolt.anticheatvolt.universal.utils.ReflectionUtils;
import com.sourcevolt.anticheatvolt.universal.warn.WarnManager;

public class SpigotVolt extends JavaPlugin {

	private static SpigotVolt INSTANCE;
	private PacketListeners packetListeners;
	public static String CHANNEL_NAME_FML = "";

	@Override
	public void onEnable() {
		INSTANCE = this;

		new File(getDataFolder().getAbsolutePath() + File.separator + "user" + File.separator + "proof").mkdirs();
		if (!new File(getDataFolder().getAbsolutePath(), "config.yml").exists()) {
			// show message before setting adapter (which create config file)
			getLogger().info("------ Source AnticheatVolt ------");
			getLogger().info("");
			getLogger().info(" > Thanks for installing Source AnticheatVolt.");
			getLogger().info("I'm trying to make the better anti-cheat has possible.");
			getLogger().info("For bug reports, false positives, or suggestions, contact the project maintainers.");
			getLogger().info("Please include your server version and relevant detection details in reports.");
			getLogger().info("");
			getLogger().info("------ Source AnticheatVolt ------");
		}
		SpigotAdapter adapter = new SpigotAdapter(this);
		Adapter.setAdapter(adapter);
		adapter.reloadConfig();
		String proxySecret = adapter.getConfig().getString("plugin-messaging.secret", "");
		getLogger().info("Internal proxy messaging secret: "
				+ (proxySecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length >= 32
						? "configured" : "not configured"));

		SpigotVersionAdapter versionAdapter = SpigotVersionAdapter.getVersionAdapter();
		Version v = versionAdapter.getVersion();
		String serverSoftware = Bukkit.getServer().getName();
		String normalizedSoftware = serverSoftware.toLowerCase(Locale.ROOT);
		if (!normalizedSoftware.contains("paper")) {
			getLogger().severe("Source AnticheatVolt requires Paper 1.21.11 or newer. Detected: " + serverSoftware);
			Bukkit.getPluginManager().disablePlugin(this);
			return;
		}
		if (!v.isKnownVersion() || !v.isNewerOrEquals(Version.V1_21_11)) {
			getLogger().severe("Source AnticheatVolt requires a known Paper protocol version 1.21.11 or newer. Detected: " + Adapter.getAdapter().getVersion());
			Bukkit.getPluginManager().disablePlugin(this);
			return;
		}
		getLogger().info("Detected server version: " + v.getName().toLowerCase(Locale.ROOT) + " (" + Adapter.getAdapter().getVersion() + ") using " + serverSoftware + " server.");

		SourceAnticheatVolt.loadSourceAnticheatVolt();


		PluginManager pm = Bukkit.getPluginManager();
		pm.registerEvents(new PlayersListeners(), this);
		// Keep rewind history fresh for stationary players; Bukkit runs this on Paper's main thread.
		Bukkit.getScheduler().runTaskTimer(this, PaperMovementHistorySampler::sampleOnlinePlayers, 1L, 5L);
		pm.registerEvents(new InventoryListeners(), this);
		pm.registerEvents(new BlockListeners(), this);
		pm.registerEvents(new EntityListeners(), this);
		pm.registerEvents(new CommandsListeners(), this);
		packetListeners = new PacketListeners();
		pm.registerEvents(packetListeners, this);
		if (v.isNewerOrEquals(Version.V1_9))
			pm.registerEvents(new ElytraListeners(), this);

		Messenger messenger = getServer().getMessenger();
		ChannelListeners channelListeners = new ChannelListeners();
		loadChannelInOut(messenger, VoltMessagesManager.CHANNEL_ID, channelListeners);
		loadChannelInOut(messenger, CHANNEL_NAME_FML = v.isNewerOrEquals(Version.V1_13) ? "fml:hs" : "FML|HS", channelListeners);

		loadCommand();

		VoltAccountStorage.setDefaultStorage("file");

		Adapter.getAdapter().getScheduler().runRepeatingAsync(() -> {
			try {
				double i = SpigotVersionAdapter.getVersionAdapter().getAverageTps() * 1.0E-6D;
				if (SourceAnticheatVolt.tpsDrop && i < 50) { // if disabled and need to be enabled
					SourceAnticheatVolt.tpsDrop = false;
				} else if (!SourceAnticheatVolt.tpsDrop && i > 50) { // if not disabled but need to be
					SourceAnticheatVolt.tpsDrop = true;
					Adapter.getAdapter().debug(Debug.GENERAL, "Disabling detection because of TPS lagspike: " + i);
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}, Duration.ofMillis(50), Duration.ofMillis(50), "source-anticheatvolt-tps");
	}

	private void loadChannelInOut(Messenger messenger, String channel, ChannelListeners event) {
		if (!messenger.getOutgoingChannels().contains(channel))
			messenger.registerOutgoingPluginChannel(this, channel);
		if (!messenger.getIncomingChannels().contains(channel))
			messenger.registerIncomingPluginChannel(this, channel, event);
	}

	private void loadCommand() {
		CommandsListeners command = new CommandsListeners();
		Configuration commandSection = Adapter.getAdapter().getConfig().getSection("commands");
		PluginCommand sourceanticheatvolt = getCommand("volt");
		sourceanticheatvolt.setExecutor(command);
		sourceanticheatvolt.setTabCompleter(command);

		PluginCommand reportCmd = getCommand("volt-report");
		if (!commandSection.getBoolean("report", true))
			unRegisterBukkitCommand(reportCmd);
		else {
			reportCmd.setExecutor(command);
			reportCmd.setTabCompleter(command);
		}

		PluginCommand kickCmd = getCommand("volt-kick");
		if (!commandSection.getBoolean("kick", true))
			unRegisterBukkitCommand(kickCmd);
		else {
			
			kickCmd.setExecutor(command);
			kickCmd.setTabCompleter(command);
		}

		PluginCommand langCmd = getCommand("volt-lang");
		if (!commandSection.getBoolean("lang", true))
			unRegisterBukkitCommand(langCmd);
		else {
			langCmd.setExecutor(command);
			langCmd.setTabCompleter(command);
		}

		PluginCommand modCmd = getCommand("volt-mod");
		if (!commandSection.getBoolean("mod", true))
			unRegisterBukkitCommand(modCmd);
		else
			modCmd.setExecutor(command);

		Configuration banConfig = BanManager.getBanConfig().getSection("commands");
		PluginCommand banCmd = getCommand("volt-ban");
		if (!banConfig.getBoolean("ban", true))
			unRegisterBukkitCommand(banCmd);
		else {
			
			banCmd.setExecutor(command);
			banCmd.setTabCompleter(command);
		}

		PluginCommand unbanCmd = getCommand("volt-unban");
		if (!banConfig.getBoolean("unban", true))
			unRegisterBukkitCommand(unbanCmd);
		else {
			
			unbanCmd.setExecutor(command);
			unbanCmd.setTabCompleter(command);
		}

		Configuration warnConfig = WarnManager.getWarnConfig().getSection("commands");
		PluginCommand warnCmd = getCommand("volt-warn");
		if (!warnConfig.getBoolean("warn", false))
			unRegisterBukkitCommand(warnCmd);
		else {
			
			warnCmd.setExecutor(command);
			warnCmd.setTabCompleter(command);
		}

		PluginCommand clearCheatCmd = getCommand("volt-clearchat");
		if (!commandSection.getBoolean("chat.clear", true))
			unRegisterBukkitCommand(clearCheatCmd);
		else {
			
			clearCheatCmd.setExecutor(command);
		}

		PluginCommand lockChatCmd = getCommand("volt-lockchat");
		if (!commandSection.getBoolean("chat.lock", true))
			unRegisterBukkitCommand(lockChatCmd);
		else {
			
			lockChatCmd.setExecutor(command);
		}
	}

	@Override
	public void onDisable() {
		if (packetListeners != null) {
			Bukkit.getOnlinePlayers().stream().map(SpigotEntityManager::getPlayer).forEach(packetListeners::left);
			packetListeners = null;
		}
		SourceAnticheatVolt.closeSourceAnticheatVolt();
	}

	public static SpigotVolt getInstance() {
		return INSTANCE;
	}

	private Object getKnownCommands(Object object) {
		try {
			Field objectField = object.getClass().getDeclaredField("knownCommands");
			objectField.setAccessible(true);
			return objectField.get(object);
		} catch (NoSuchFieldException e) {
			Class<?> clazz = object.getClass();
			try {
				return clazz.getMethod("getKnownCommands").invoke(object);
			} catch (Exception e1) {
				e1.printStackTrace();
				return null;
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public void unRegisterBukkitCommand(PluginCommand cmd) {
		try {
			Object result = ReflectionUtils.getPrivateField(this.getServer().getPluginManager(), "commandMap");
			HashMap<?, ?> knownCommands = (HashMap<?, ?>) getKnownCommands(result);
			knownCommands.remove(cmd.getName());
			for (String alias : cmd.getAliases())
				if (knownCommands.containsKey(alias) && knownCommands.get(alias).toString().contains(this.getName()))
					knownCommands.remove(alias);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public static void sendPluginMessage(byte[] rawMessage) {
		Player player = Utils.getFirstOnlinePlayer();
		if (player == null) {
			getInstance().getLogger().severe("Could not send plugin message to proxy because there are no player online.");
			return;
		}

		try {
			String secret = Adapter.getAdapter().getConfig().getString("plugin-messaging.secret", "");
			byte[] authenticatedMessage = PluginMessageSecurity.sign(rawMessage, secret);
			player.sendPluginMessage(getInstance(), VoltMessagesManager.CHANNEL_ID, authenticatedMessage);
		} catch (IllegalArgumentException invalidSecurityConfiguration) {
			getInstance().getLogger().severe("Could not send authenticated proxy plugin message. Configure the same plugin-messaging.secret (at least 32 UTF-8 bytes) on Paper and Velocity. Cross-server message was dropped.");
		}
	}
}
