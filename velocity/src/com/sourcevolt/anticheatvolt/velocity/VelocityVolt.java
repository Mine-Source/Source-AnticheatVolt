package com.sourcevolt.anticheatvolt.velocity;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.slf4j.Logger;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessagesManager;
import com.sourcevolt.anticheatvolt.universal.storage.account.VoltAccountStorage;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.PluginManager;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.LegacyChannelIdentifier;

public class VelocityVolt {

	private static VelocityVolt instance;

	public static VelocityVolt getInstance() {
		return instance;
	}

	public static final LegacyChannelIdentifier SOURCE_ANTICHEAT_VOLT_CHANNEL_ID = new LegacyChannelIdentifier(VoltMessagesManager.CHANNEL_ID);

	private static final String MYSQL_DRIVER_URL = "https://repo1.maven.org/maven2/mysql/mysql-connector-java/8.0.25/mysql-connector-java-8.0.25.jar";
	private static final String MYSQL_DRIVER_FILE_NAME = "mysql-connector-java-8.0.25.jar";
	private static final long MAX_MYSQL_DRIVER_BYTES = 16L * 1024L * 1024L;
	private static final String EXPECTED_MYSQL_DRIVER_HASH_STRING = "F8B9123ACD13058C941AFF25F308C9ED8000BB73";
	private static final byte[] EXPECTED_MYSQL_DRIVER_HASH = UniversalUtils.stringToHex(EXPECTED_MYSQL_DRIVER_HASH_STRING);

	private final ProxyServer server;
	private final Logger logger;
	private final PluginContainer container;
	private final PluginManager pluginManager;

	@Inject
	public VelocityVolt(ProxyServer server, Logger logger, PluginContainer container, PluginManager pluginManager) {
		instance = this;
		this.server = server;
		this.logger = logger;
		this.container = container;
		this.pluginManager = pluginManager;
	}

	public ProxyServer getServer() {
		return server;
	}

	public Logger getLogger() {
		return logger;
	}

	public PluginContainer getContainer() {
		return container;
	}

	@Subscribe
	public void onProxyInitialization(ProxyInitializeEvent event) {
		getLogger().info("Loading Source AnticheatVolt");
		server.getEventManager().register(this, new VelocityListeners());
		server.getChannelRegistrar().register(SOURCE_ANTICHEAT_VOLT_CHANNEL_ID);
		server.getCommandManager().register("volt", new VoltProxyCommand());

        VelocityAdapter adapter = new VelocityAdapter(this);
        Adapter.setAdapter(adapter);
        adapter.reloadConfig();
        String proxySecret = adapter.getConfig().getString("plugin-messaging.secret", "");
        getLogger().info("Internal proxy messaging secret: "
                + (proxySecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length >= 32
                        ? "configured" : "not configured"));
        // Only download the optional MySQL driver when the administrator has
        // explicitly enabled MySQL storage. Normal startup must not make a
        // network request for an unused database dependency.
        if (Adapter.getAdapter().getConfig().getBoolean("Database.isActive")
                && Adapter.getAdapter().getConfig().getString("Database.type", "mysql").equalsIgnoreCase("mysql")) {
            downloadAndInstallMysqlDriverIfNeeded();
        }
        SourceAnticheatVolt.loadSourceAnticheatVolt();

		VoltAccountStorage.setDefaultStorage("database");

		getLogger().info("Source AnticheatVolt enabled for server version " + getServer().getVersion().getVersion());
	}

	@Subscribe
	public void onProxyDisable(ProxyShutdownEvent e) {
		SourceAnticheatVolt.closeSourceAnticheatVolt();
	}

	public final File getDataFolder() {
		return new File("./plugins/SourceAnticheatVolt");
	}

	private void downloadAndInstallMysqlDriverIfNeeded() {
		Path mysqlDriverPath = Paths.get("plugins", "SourceAnticheatVolt", MYSQL_DRIVER_FILE_NAME).toAbsolutePath();

		if (Files.isDirectory(mysqlDriverPath)) {
			getLogger().error("Unexpected directory at {}. Can't download and use MYSQL driver.", mysqlDriverPath);
			return;
		}

		try {
			Files.createDirectories(mysqlDriverPath.getParent());
		} catch (IOException e) {
			getLogger().error("Failed to create Source AnticheatVolt configuration directory.", e);
			return;
		}

		if (Files.exists(mysqlDriverPath)) {
			if (hasExpectedMysqlDriverHash(mysqlDriverPath)) {
				try {
					pluginManager.addToClasspath(this, mysqlDriverPath);
					getLogger().info("Loaded verified MySQL driver.");
					return;
				} catch (Exception e) {
					getLogger().error("Failed to add verified MySQL driver to classpath: {}", mysqlDriverPath, e);
				}
			} else {
				getLogger().error("Existing MySQL driver checksum mismatch. Replacing the untrusted file.");
			}
		}

		Path temporaryPath = mysqlDriverPath.resolveSibling(mysqlDriverPath.getFileName() + ".download");
		try {
			Files.deleteIfExists(temporaryPath);
			URL url = new URL(MYSQL_DRIVER_URL);
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setConnectTimeout(10_000);
			connection.setReadTimeout(20_000);
			connection.setInstanceFollowRedirects(true);
			connection.setUseCaches(false);
			connection.setRequestProperty("User-Agent", "Source AnticheatVolt - " + container.getDescription().getVersion());
			try {
				int status = connection.getResponseCode();
				if (status < 200 || status >= 300) {
					throw new IOException("MySQL driver download returned HTTP " + status);
				}
				MessageDigest messageDigest = MessageDigest.getInstance("SHA-1");
				try (InputStream inputStream = connection.getInputStream();
						DigestInputStream digestInputStream = new DigestInputStream(inputStream, messageDigest)) {
					copyBounded(digestInputStream, temporaryPath, MAX_MYSQL_DRIVER_BYTES);
				}
				byte[] digest = messageDigest.digest();
				if (!MessageDigest.isEqual(EXPECTED_MYSQL_DRIVER_HASH, digest)) {
					String digestString = UniversalUtils.hexToString(digest);
					getLogger().error("MySQL driver SHA-1 checksum mismatch! Expected {} but got {}.",
							EXPECTED_MYSQL_DRIVER_HASH_STRING, digestString);
					return;
				}
				Files.move(temporaryPath, mysqlDriverPath, StandardCopyOption.REPLACE_EXISTING);
				pluginManager.addToClasspath(this, mysqlDriverPath);
				getLogger().info("Downloaded and verified the MySQL driver.");
			} finally {
				connection.disconnect();
			}
		} catch (IOException | NoSuchAlgorithmException e) {
			getLogger().error("Failed to download or verify the MySQL driver.", e);
		} finally {
			try {
				Files.deleteIfExists(temporaryPath);
			} catch (IOException e) {
				getLogger().warn("Could not remove temporary MySQL driver file: {}", temporaryPath, e);
			}
		}
	}

	static long copyBounded(InputStream input, Path destination, long maximumBytes) throws IOException {
		if (maximumBytes <= 0L) {
			throw new IllegalArgumentException("maximumBytes must be positive");
		}
		byte[] buffer = new byte[8192];
		long total = 0L;
		try (OutputStream output = Files.newOutputStream(destination)) {
			int read;
			while ((read = input.read(buffer)) != -1) {
				if (read > maximumBytes - total) {
					throw new IOException("Downloaded file exceeds the " + maximumBytes + " byte limit");
				}
				output.write(buffer, 0, read);
				total += read;
			}
		}
		return total;
	}

	private boolean hasExpectedMysqlDriverHash(Path path) {
		try {
			long size = Files.size(path);
			if (size <= 0L || size > MAX_MYSQL_DRIVER_BYTES) {
				return false;
			}
			MessageDigest messageDigest = MessageDigest.getInstance("SHA-1");
			try (InputStream inputStream = Files.newInputStream(path);
					DigestInputStream digestInputStream = new DigestInputStream(inputStream, messageDigest)) {
				byte[] buffer = new byte[8192];
				while (digestInputStream.read(buffer) != -1) {
					// Consume the complete file so the digest is calculated.
				}
			}
			return MessageDigest.isEqual(EXPECTED_MYSQL_DRIVER_HASH, messageDigest.digest());
		} catch (IOException | NoSuchAlgorithmException e) {
			getLogger().warn("Could not verify existing MySQL driver: {}", path, e);
			return false;
		}
	}
}
