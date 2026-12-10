package com.sourcevolt.anticheatvolt.universal.storage.proof.database;

import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Proof;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.database.Database;
import com.sourcevolt.anticheatvolt.universal.database.DatabaseMigrator;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.storage.proof.NegativityProofStorage;
import com.sourcevolt.anticheatvolt.universal.storage.proof.OldProofFileMigration;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class DatabaseNegativityProofStorage extends NegativityProofStorage {

	public DatabaseNegativityProofStorage() {
		synchronized (Database.class) {
		try {
			Connection connection = Database.getConnection();
			if (connection != null) {
				DatabaseMigrator.executeRemainingMigrations(connection, "proofs");
			} else {
				Adapter.getAdapter().getLogger().warn("Can't load proof storage because the database isn't fully available.");
			}
		} catch (SQLException e) {
			Adapter.getAdapter().getLogger().printError("Proof database migration failed.", e);
		}
	
		}}
	
	@Override
	public void enable() {
		try {
			File folder = Adapter.getAdapter().getDataFolder().toPath().resolve("user").resolve("proof").toFile();
			if (!folder.exists()) return;
			File[] files = folder.listFiles();
			if (files == null) throw new IllegalStateException("Cannot list legacy proof files in " + folder);

			int migrated = 0;
			for (File file : files) {
				if (!file.isFile()) continue;
				String fileName = file.getName();
				int extension = fileName.lastIndexOf('.');
				if (extension <= 0) continue;
				UUID uuid;
				try {
					uuid = UUID.fromString(fileName.substring(0, extension));
				} catch (IllegalArgumentException ignored) {
					continue;
				}

				List<Proof> proofs;
				if (fileName.endsWith(".txt")) {
					proofs = Files.readAllLines(file.toPath()).stream()
							.map(line -> OldProofFileMigration.getProof(uuid, line))
							.filter(java.util.Objects::nonNull)
							.collect(Collectors.toList());
				} else if (fileName.endsWith(".yml")) {
					proofs = NegativityProofStorage.getStorages().get("file").getProof(uuid).join();
					if (proofs.isEmpty() && file.length() > 0) {
						throw new IllegalStateException("Legacy proof file produced no records; keeping it to avoid data loss: " + file);
					}
				} else {
					continue;
				}

				// Keep the source file unless every database write has completed successfully.
				saveProofsAsync(proofs).join();
				if (!file.delete()) {
					throw new IllegalStateException("Proofs were migrated but the legacy file could not be deleted: " + file);
				}
				migrated++;
			}
			if (migrated > 0) {
				Adapter.getAdapter().getLogger().info("Migrated " + migrated + " legacy proof files to the database.");
			}
			if (folder.isDirectory() && folder.list() != null && folder.list().length == 0) folder.delete();
		} catch (Exception e) {
			Adapter.getAdapter().getLogger().printError("Failed to migrate old proof file to new database. Unmigrated source files were retained.", e);
		}
	}

	@Override
	public CompletableFuture<List<Proof>> getProof(UUID playerId) {
		return CompletableFuture.supplyAsync(() -> {
				synchronized (Database.class) {
			List<Proof> proofs = new ArrayList<>();
			try (PreparedStatement stm = Database.getConnection()
					.prepareStatement("SELECT * FROM negativity_proofs WHERE uuid = ?")) {
				stm.setString(1, playerId.toString());
				try (ResultSet result = stm.executeQuery()) {
					while (result.next()) {
						proofs.add(getWithSet(result));
					}
				}
			} catch (SQLException e) {
				Adapter.getAdapter().getLogger().printError("Failed to load proofs for player " + playerId + ".", e);
			}
			return proofs;
		
				}});
	}

	@Override
	public CompletableFuture<List<Proof>> getProofForCheat(UUID playerId, CheatKeys key) {
		return CompletableFuture.supplyAsync(() -> {
				synchronized (Database.class) {
			List<Proof> proofs = new ArrayList<>();
			try (PreparedStatement stm = Database.getConnection()
					.prepareStatement("SELECT * FROM negativity_proofs WHERE uuid = ? AND cheat_key = ?")) {
				stm.setString(1, playerId.toString());
				stm.setString(2, key.getLowerKey());
				try (ResultSet result = stm.executeQuery()) {
					while (result.next()) {
						proofs.add(getWithSet(result));
					}
				}
			} catch (SQLException e) {
				Adapter.getAdapter().getLogger().printError("Failed to load proofs for player " + playerId + " and check " + key + ".", e);
			}
			return proofs;
		
				}});
	}

	private Proof getWithSet(ResultSet rs) throws SQLException {
		return new Proof(rs.getInt("id"), UUID.fromString(rs.getString("uuid")), ReportType.valueOf(rs.getString("report_type")), CheatKeys.fromLowerKey(rs.getString("cheat_key")),
				rs.getString("check_name"), rs.getInt("ping"), rs.getLong("amount"), rs.getInt("reliability"),
				rs.getTimestamp("time"), rs.getString("check_informations"),
				Version.valueOf(rs.getString("version")), rs.getLong("warn"), sqlToSql(rs.getString("tps")));
	}

	private static String tpsToSql(double[] tps) {
		StringJoiner sql = new StringJoiner(";");
		for (double d : tps)
			sql.add(String.valueOf(d));
		return sql.toString();
	}

	private double[] sqlToSql(String sql) {
		String[] args = sql.split(";");
		double[] tps = new double[args.length];
		for(int i = 0; i < args.length; i++) {
			String s = args[i];
			if (s.isEmpty() || !UniversalUtils.isDouble(s))
				continue;
			tps[i] = Double.parseDouble(s);
		}
		return tps;
	}

	@Override
	public void saveProof(Proof proof) {
		saveProofsAsync(java.util.Collections.singletonList(proof)).exceptionally(error -> {
			Adapter.getAdapter().getLogger().printError("Failed to save proof " + proof, unwrap(error));
			return null;
		});
	}

	private CompletableFuture<Void> saveProofsAsync(List<Proof> proofs) {
		if (proofs.isEmpty()) return CompletableFuture.completedFuture(null);
		return CompletableFuture.runAsync(() -> {
			synchronized (Database.class) {
				try {
					persistProofBatch(Database.getConnection(), proofs);
				} catch (SQLException e) {
					throw new CompletionException("Failed to persist proof batch atomically", e);
				}
			}
		});
	}

	/** Package-visible for deterministic transaction tests without a live database. */
	static void persistProofBatch(Connection connection, List<Proof> proofs) throws SQLException {
		boolean previousAutoCommit = connection.getAutoCommit();
		boolean committed = false;
		Throwable operationFailure = null;
		try {
			connection.setAutoCommit(false);
			try (PreparedStatement stm = connection.prepareStatement(
					"INSERT INTO negativity_proofs(uuid, report_type, cheat_key, check_name, ping, amount, reliability, time, check_informations, version, warn, tps) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)")) {
				for (Proof proof : proofs) {
					stm.setString(1, proof.getUUID().toString());
					stm.setString(2, proof.getReportType().name());
					stm.setString(3, proof.getCheatKey().getLowerKey());
					stm.setString(4, proof.getCheckName());
					stm.setInt(5, proof.getPing());
					stm.setLong(6, proof.getAmount());
					stm.setInt(7, proof.getReliability());
					stm.setTimestamp(8, proof.getTime());
					stm.setString(9, proof.getCheckInformations());
					stm.setString(10, proof.getVersion().name());
					stm.setLong(11, proof.getWarn());
					stm.setString(12, tpsToSql(proof.getTps()));
					stm.executeUpdate();
				}
			}
			connection.commit();
			committed = true;
		} catch (SQLException | RuntimeException failure) {
			operationFailure = failure;
			try {
				connection.rollback();
			} catch (SQLException rollbackFailure) {
				failure.addSuppressed(rollbackFailure);
			}
			if (failure instanceof SQLException sqlFailure) throw sqlFailure;
			throw (RuntimeException) failure;
		} finally {
			try {
				connection.setAutoCommit(previousAutoCommit);
			} catch (SQLException restoreFailure) {
				if (operationFailure != null) {
					operationFailure.addSuppressed(restoreFailure);
				} else if (committed) {
					Adapter.getAdapter().getLogger().printError(
							"Proof batch committed, but JDBC auto-commit could not be restored; closing the shared connection.",
							restoreFailure);
					try {
						connection.close();
					} catch (SQLException closeFailure) {
						restoreFailure.addSuppressed(closeFailure);
					}
				} else {
					throw restoreFailure;
				}
			}
		}
	}

	private Throwable unwrap(Throwable error) {
		return error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
	}
}
