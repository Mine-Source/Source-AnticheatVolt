package com.sourcevolt.anticheatvolt.universal.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;

public class Database {

	private static Connection connection;
	private static String url, username, password;
	public static boolean hasCustom = false;
	private static long lastValidityCheck = 0;
	private static DatabaseType databaseType;

	/**
	 * Create a connection to the database
	 * 
	 * @param url the database URL such as 127.0.0.1/mySchema
	 * @param username the database username
	 * @param password the user password
	 */
	public static synchronized void connect(String url, String username, String password) {
		Database.url = url;
		Database.username = username;
		Database.password = password;
		try {
			if (databaseType == null) {
				throw new SQLException("Database type has not been configured");
			}
			databaseType.loadDriver();
			Connection replacement = DriverManager.getConnection(
					"jdbc:" + databaseType.getType() + "://" + url + "?autoReconnect=true", username, password);
			Connection previous = connection;
			connection = replacement;
			lastValidityCheck = System.currentTimeMillis();
			Database.hasCustom = true;
			Adapter.getAdapter().getLogger().info("Connection to database " + url + " (with " + databaseType.getName() + ") done !");
			if (previous != null && previous != replacement) {
				try {
					previous.close();
				} catch (SQLException closeFailure) {
					Adapter.getAdapter().getLogger().printError("Failed to close the replaced database connection.", closeFailure);
				}
			}
		} catch (SQLException e) {
			connection = null;
			Adapter.getAdapter().getLogger().printError("Failed to connect to database " + url + ".", e);
		}
	}

	/**
	 * Get the database connection
	 * If null or closed, it will re-connect.
	 * 
	 * @return the database connection
	 * 
	 * @throws SQLException if the connection cannot be re-open
	 * @throws IllegalStateException if your are trying to use DB without active it
	 */
	public static synchronized Connection getConnection() throws SQLException {
		if (!hasCustom) {
			throw new IllegalStateException("You are trying to use database without active it.");
		}
		if (connection == null || connection.isClosed() || !isConnectionValid()) {
			connect(url, username, password);
		}
		if (connection == null || connection.isClosed()) {
			throw new SQLException("Database connection is unavailable; reconnect attempt failed");
		}
		return connection;
	}

	private static boolean isConnectionValid() throws SQLException {
		long now = System.currentTimeMillis();
		// The connection may die if not used for some time, here we check each 15 minutes
		if (now - lastValidityCheck > 900_000) {
			lastValidityCheck = now;
			return connection.isValid(1);
		}
		return true;
	}

	/**
	 * Close the connection if not null
	 */
	public static synchronized void close() {
		Connection current = connection;
		connection = null;
		if (current == null) {
			return;
		}
		try {
			current.close();
		} catch (SQLException e) {
			Adapter.getAdapter().getLogger().printError("Failed to close the database connection.", e);
		}
	}

	/**
	 * Load database
	 * Don't try to connect if has custom is on false
	 */
	public static void init() {
		Configuration store = Adapter.getAdapter().getConfig();
		if (hasCustom = store.getBoolean("Database.isActive")) {
			databaseType = DatabaseType.valueOf(store.getString("Database.type", "mysql").toUpperCase(Locale.ROOT));
			Database.connect(store.getString("Database.url"),
					store.getString("Database.user"),
					store.getString("Database.password"));
		}
	}
	
	public static enum DatabaseType {
		MARIA("mariadb", "MariaDB", () -> {
			try {
				Class.forName("org.mariadb.jdbc.Driver");
			} catch (ClassNotFoundException e) {
				Adapter.getAdapter().getLogger().warn("Cannot find driver for MariaDB.");
			}
		}),
		MYSQL("mysql", "MySQL", () -> {
			try {
				Class.forName("com.mysql.cj.jdbc.Driver"); // check for new driver
			} catch (ClassNotFoundException e1) {
				try {
					Class.forName("com.mysql.jdbc.Driver"); // check old driver
				} catch (ClassNotFoundException e2) {
					Adapter.getAdapter().getLogger().warn("Cannot find driver for MySQL.");
				}
			}
		});
		
		private final String type, name;
		private final Runnable driverLoader;
		
		private DatabaseType(String type, String name, Runnable driverLoader) {
			this.type = type;
			this.name = name;
			this.driverLoader = driverLoader;
		}
		
		public String getName() {
			return name;
		}
		
		public String getType() {
			return type;
		}
		
		public void loadDriver() {
			driverLoader.run();
		}
	}
}
