package com.sourcevolt.anticheatvolt.universal.ban.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanStatus;
import com.sourcevolt.anticheatvolt.universal.database.Database;
import com.sourcevolt.anticheatvolt.universal.database.DatabaseMigrator;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class DatabaseBanLogsStorage implements BanLogsStorage {

	public DatabaseBanLogsStorage() {
		 synchronized (Database.class) {
		try {
			Connection connection = Database.getConnection();
			if (connection != null) {
				DatabaseMigrator.executeRemainingMigrations(connection, "bans/logs");
			}
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to execute ban logs database migration.", e);
		}
	
		 }}

	@Override
	public List<Ban> load(UUID playerId) {
		 synchronized (Database.class) {
		List<Ban> loadedBans = new ArrayList<>();
		try (PreparedStatement stm = Database.getConnection().prepareStatement("SELECT * FROM sourceanticheatvolt_bans_log WHERE id = ?")) {
			stm.setString(1, playerId.toString());

			try (ResultSet rs = stm.executeQuery()) {
				while (rs.next()) {
					String reason = rs.getString("reason");
					long expirationTime = rs.getLong("expiration_time");
					String cheatName = rs.getString("cheat_name");
					String bannedBy = rs.getString("banned_by");
					String ip = rs.getString("ip");
					BanStatus status = rs.getBoolean("revoked") ? BanStatus.REVOKED : BanStatus.EXPIRED;
					Timestamp executionTimestamp = rs.getTimestamp("execution_time");
					long executionTime = executionTimestamp == null ? -1 : executionTimestamp.getTime();
					Timestamp revocationTimestamp = rs.getTimestamp("revocation_time");
					long revocationTime = revocationTimestamp == null ? -1 : revocationTimestamp.getTime();
					loadedBans.add(new Ban(playerId, reason, bannedBy, SanctionnerType.UNKNOW, expirationTime, cheatName, ip, status, executionTime, revocationTime));
				}
			}
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to load ban history for player " + playerId + ".", e);
		}

		return loadedBans;
	
		 }}

	@Override
	public void save(Ban ban) {
		 synchronized (Database.class) {
		try (PreparedStatement stm = Database.getConnection().prepareStatement(
				"INSERT INTO sourceanticheatvolt_bans_log (id, reason, banned_by, expiration_time, cheat_name, ip, revoked, execution_time, revocation_time) VALUES (?,?,?,?,?,?,?,?,?)")) {
			stm.setString(1, ban.getPlayerId().toString());
			stm.setString(2, ban.getReason());
			stm.setString(3, ban.getBannedBy());
			stm.setLong(4, ban.getExpirationTime());
			stm.setString(5, UniversalUtils.truncate(ban.getCheatName(), 64));
			stm.setString(6, ban.getIp());
			stm.setBoolean(7, ban.getStatus() == BanStatus.REVOKED);
			stm.setTimestamp(8, ban.getExecutionTime() >= 0 ? new Timestamp(ban.getExecutionTime()) : null);
			stm.setTimestamp(9, ban.getRevocationTime() >= 0 ? new Timestamp(ban.getRevocationTime()) : null);
			stm.executeUpdate();
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to save ban history for player " + ban.getPlayerId() + ".", e);
		}
	
		 }}
}
