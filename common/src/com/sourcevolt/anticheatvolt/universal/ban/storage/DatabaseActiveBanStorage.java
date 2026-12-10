package com.sourcevolt.anticheatvolt.universal.ban.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanStatus;
import com.sourcevolt.anticheatvolt.universal.database.Database;
import com.sourcevolt.anticheatvolt.universal.database.DatabaseMigrator;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class DatabaseActiveBanStorage implements ActiveBanStorage {

	public DatabaseActiveBanStorage() {
		 synchronized (Database.class) {
		try {
			Connection connection = Database.getConnection();
			if (connection != null) {
				DatabaseMigrator.executeRemainingMigrations(connection, "bans/active");
			}
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to execute active bans database migration.", e);
		}
	
		 }}

	@Nullable
	@Override
	public Ban load(UUID playerId) {
		 synchronized (Database.class) {
		try (PreparedStatement stm = Database.getConnection().prepareStatement("SELECT * FROM sourceanticheatvolt_bans_active WHERE id = ?")) {
			stm.setString(1, playerId.toString());

			try (ResultSet rs = stm.executeQuery()) {
				if (!rs.next()) {
					return null;
				}
				return getBan(rs);
			}
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to load active ban for player " + playerId + ".", e);
		}

		return null;
	
		 }}

	@Override
	public void save(Ban ban) {
		 synchronized (Database.class) {
		try (PreparedStatement stm = Database.getConnection().prepareStatement(
				"REPLACE INTO sourceanticheatvolt_bans_active (id, reason, banned_by, expiration_time, cheat_name, ip, execution_time) VALUES (?,?,?,?,?,?,?)")) {
			stm.setString(1, ban.getPlayerId().toString());
			stm.setString(2, ban.getReason());
			stm.setString(3, ban.getBannedBy());
			stm.setLong(4, ban.getExpirationTime());
			stm.setString(5, UniversalUtils.truncate(ban.getCheatName(), 64));
			stm.setString(6, ban.getIp());
			stm.setTimestamp(7, ban.getExecutionTime() >= 0 ? new Timestamp(ban.getExecutionTime()) : null);
			stm.executeUpdate();
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to save active ban for player " + ban.getPlayerId() + ".", e);
		}
	
		 }}

	@Override
	public void remove(UUID playerId) {
		 synchronized (Database.class) {
		Adapter ada = Adapter.getAdapter();
		try (PreparedStatement stm = Database.getConnection().prepareStatement("DELETE FROM sourceanticheatvolt_bans_active WHERE id = ?")) {
			stm.setString(1, playerId.toString());
			stm.executeUpdate();
		} catch (SQLException e) {
			ada.getLogger().printError("Failed to remove active ban for player " + playerId + ".", e);
		}
	
		 }}
	
	@Override
	public List<Ban> loadBanOnIP(String ip) {
		 synchronized (Database.class) {
		List<Ban> list = new ArrayList<>();
		try (PreparedStatement stm = Database.getConnection().prepareStatement("SELECT * FROM sourceanticheatvolt_bans_active WHERE ip = ?")) {
			stm.setString(1, ip);

			try (ResultSet rs = stm.executeQuery()) {
				while (rs.next()) {
					list.add(getBan(rs));
				}
			}
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to load active bans for IP " + ip + ".", e);
		}
		return list;
	
		 }}
	

	@Override
	public List<Ban> getAll() {
		 synchronized (Database.class) {
		try (PreparedStatement stm = Database.getConnection().prepareStatement("SELECT * FROM sourceanticheatvolt_bans_active")) {
			List<Ban> list = new ArrayList<>();
			try (ResultSet rs = stm.executeQuery()) {
				while (rs.next()) {
					list.add(getBan(rs));
				}
			}
			return list;
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to load all active bans.", e);
		}
		return new ArrayList<Ban>();
	
		 }}

	private Ban getBan(ResultSet rs) throws SQLException {
		UUID playerId = UUID.fromString(rs.getString("id"));
		String reason = rs.getString("reason");
		long expirationTime = rs.getLong("expiration_time");
		String cheatName = rs.getString("cheat_name");
		String bannedBy = rs.getString("banned_by");
		String ip = rs.getString("ip");
		Timestamp executionTimestamp = rs.getTimestamp("execution_time");
		long executionTime = executionTimestamp == null ? -1 : executionTimestamp.getTime();
		return new Ban(playerId, reason, bannedBy, SanctionnerType.UNKNOW, expirationTime, cheatName, ip, BanStatus.ACTIVE, executionTime);
	}
}
