package com.sourcevolt.anticheatvolt.common.special;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.HttpsURLConnection;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;
import com.sourcevolt.anticheatvolt.universal.utils.IpRangeIndex;

public class VpnChecker extends Special implements Listeners {
    private static final String VPN_IPV4 = "https://raw.githubusercontent.com/X4BNet/lists_vpn/main/output/vpn/ipv4.txt";
    private static final String VPN_IPV6 = "https://raw.githubusercontent.com/X4BNet/lists_vpn/main/output/vpn/ipv6.txt";
    private static final String HOSTING_IPV4 = "https://raw.githubusercontent.com/X4BNet/lists_vpn/main/output/datacenter/ipv4.txt";
    private static final String HOSTING_IPV6 = "https://raw.githubusercontent.com/X4BNet/lists_vpn/main/output/datacenter/ipv6.txt";
    private static final String TOR_EXITS = "https://check.torproject.org/torbulkexitlist";
    private static final int MAX_FEED_BYTES = 8 * 1024 * 1024;
    private static final int MAX_FEED_LINES = 250_000;
    private static final long MAX_SNAPSHOT_BYTES = 5L * MAX_FEED_BYTES + 1024L * 1024L;
    private static final int MIN_VPN_RANGES = 1_000;
    private static final int MIN_HOSTING_RANGES = 1_000;
    private static final int MIN_TOR_ADDRESSES = 100;
    private static final String SNAPSHOT_HEADER = "SOURCE-IP-INTELLIGENCE-V1";
    private static final AtomicBoolean REFRESH_IN_PROGRESS = new AtomicBoolean();
    private static volatile ScheduledTask refreshTask;

    private final Path databaseFolder = Adapter.getAdapter().getDataFolder().toPath().resolve("vpn-intelligence");
    private final Path snapshotFile = databaseFolder.resolve("ip-intelligence.snapshot");
    private volatile Snapshot snapshot = Snapshot.empty();

    public VpnChecker() {
        super(SpecialKeys.VPN_CHECKER, Materials.EYE_OF_ENDER);
        // Load cached data even while the special is disabled, so enabling it
        // from the GUI does not require a restart.
        boolean databaseEnabled = getConfig().getBoolean("database.enabled", true);
        if (databaseEnabled) loadLocalDatabase();
        ScheduledTask previousRefreshTask = refreshTask;
        if (previousRefreshTask != null) previousRefreshTask.cancel();
        refreshTask = null;
        if (databaseEnabled && getConfig().getBoolean("database.auto-update", true)) {
            if (shouldRefresh()) refreshAsync();
            long refreshHours = Math.max(1L, Math.min(720L,
                    getConfig().getLong("database.refresh-hours", 24L)));
            refreshTask = Scheduler.getInstance().runRepeatingAsync(this::refreshIfDue,
                    Duration.ofMinutes(1), Duration.ofHours(refreshHours), "source-ip-intelligence");
        }
    }

    @EventListener
    public void onLogin(LoginEvent event) {
        if (event.getLoginResult() != Result.ALLOWED || !isActive()
                || !getConfig().getBoolean("database.enabled", true) || event.getAddress() == null) return;
        String ip = event.getAddress().getHostAddress();
        if (ip == null || ip.isBlank()) return;

        Snapshot current = snapshot;
        VpnResult result = new VpnResult(ip, current.vpn.contains(ip),
                current.tor.contains(ip), current.hosting.contains(ip));
        if (result.isVPN() || result.isProxy()) {
            manageVpn(event, result);
        }
    }

    private void refreshAsync() {
        if (!REFRESH_IN_PROGRESS.compareAndSet(false, true)) return;
        CompletableFuture.runAsync(() -> {
            try {
                refreshDatabase();
            } finally {
                REFRESH_IN_PROGRESS.set(false);
            }
        });
    }

    private void refreshIfDue() {
        if (shouldRefresh()) refreshAsync();
    }

    private void loadLocalDatabase() {
        try {
            Files.createDirectories(databaseFolder);
            if (Files.isRegularFile(snapshotFile)) {
                snapshot = readSnapshot();
            } else {
                List<String> vpn4 = readLegacyFeed("vpn-ipv4.txt");
                List<String> vpn6 = readLegacyFeed("vpn-ipv6.txt");
                List<String> hosting4 = readLegacyFeed("hosting-ipv4.txt");
                List<String> hosting6 = readLegacyFeed("hosting-ipv6.txt");
                List<String> tor = readLegacyFeed("tor-exits.txt");
                snapshot = createSnapshot(vpn4, vpn6, hosting4, hosting6, tor);
            }
            Adapter.getAdapter().getLogger().info("Loaded local IP intelligence: VPN=" + snapshot.vpn.size()
                    + ", Tor exits=" + snapshot.tor.size() + ", hosting=" + snapshot.hosting.size() + " network ranges.");
        } catch (Exception failure) {
            Adapter.getAdapter().getLogger().warn("Could not load local IP intelligence; VPN checks will fail open: "
                    + failure.getClass().getSimpleName());
            quarantineCorruptSnapshot();
        }
    }

    private void quarantineCorruptSnapshot() {
        if (!Files.exists(snapshotFile)) return;
        try {
            Path quarantined = databaseFolder.resolve("ip-intelligence.snapshot.corrupt");
            Files.move(snapshotFile, quarantined, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // Keep the original file for manual recovery if it cannot be quarantined.
        }
    }

    private List<String> readLegacyFeed(String name) throws IOException {
        Path file = databaseFolder.resolve(name);
        if (!Files.isRegularFile(file) || Files.size(file) > MAX_FEED_BYTES) return Collections.emptyList();
        return Files.readAllLines(file, StandardCharsets.UTF_8);
    }

    private Snapshot createSnapshot(List<String> vpn4, List<String> vpn6,
            List<String> hosting4, List<String> hosting6, List<String> tor) {
        IpRangeIndex vpn = buildIndex(vpn4, vpn6);
        IpRangeIndex hosting = buildIndex(hosting4, hosting6);
        IpRangeIndex torIndex = buildIndex(tor);
        return new Snapshot(vpn, torIndex, hosting, vpn4, vpn6, hosting4, hosting6, tor);
    }

    private Snapshot readSnapshot() throws IOException, NoSuchAlgorithmException {
        if (Files.size(snapshotFile) > MAX_SNAPSHOT_BYTES) {
            throw new IOException("IP intelligence snapshot exceeds the configured size limit");
        }
        String content = Files.readString(snapshotFile, StandardCharsets.UTF_8);
        int firstBreak = content.indexOf('\n');
        int secondBreak = firstBreak < 0 ? -1 : content.indexOf('\n', firstBreak + 1);
        if (firstBreak < 0 || secondBreak < 0
                || !SNAPSHOT_HEADER.equals(content.substring(0, firstBreak))) {
            throw new IOException("Invalid IP intelligence snapshot header");
        }
        String expectedHash = content.substring(firstBreak + 1, secondBreak);
        String payload = content.substring(secondBreak + 1);
        String actualHash = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8)));
        if (!actualHash.equals(expectedHash)) throw new IOException("IP intelligence snapshot checksum mismatch");

        List<String> vpn4 = new ArrayList<>(), vpn6 = new ArrayList<>();
        List<String> hosting4 = new ArrayList<>(), hosting6 = new ArrayList<>(), tor = new ArrayList<>();
        for (String line : payload.split("\\R")) {
            if (line.isEmpty()) continue;
            int separator = line.indexOf('|');
            if (separator <= 0 || separator == line.length() - 1) {
                throw new IOException("Malformed IP intelligence snapshot record");
            }
            String category = line.substring(0, separator);
            String cidr = line.substring(separator + 1);
            switch (category) {
                case "vpn4": vpn4.add(cidr); break;
                case "vpn6": vpn6.add(cidr); break;
                case "hosting4": hosting4.add(cidr); break;
                case "hosting6": hosting6.add(cidr); break;
                case "tor": tor.add(cidr); break;
                default: throw new IOException("Unknown IP intelligence snapshot category");
            }
        }
        Snapshot loaded = createSnapshot(vpn4, vpn6, hosting4, hosting6, tor);
        if (loaded.vpn.size() < MIN_VPN_RANGES
                || buildIndex(vpn4).size() < MIN_VPN_RANGES || buildIndex(vpn6).size() < 10) {
            throw new IOException("Snapshot has too few valid VPN IPv4/IPv6 ranges");
        }
        return loaded;
    }

    private void writeSnapshot(List<String> vpn4, List<String> vpn6,
            List<String> hosting4, List<String> hosting6, List<String> tor) throws IOException {
        StringBuilder payload = new StringBuilder();
        appendRecords(payload, "vpn4", vpn4);
        appendRecords(payload, "vpn6", vpn6);
        appendRecords(payload, "hosting4", hosting4);
        appendRecords(payload, "hosting6", hosting6);
        appendRecords(payload, "tor", tor);
        String data = payload.toString();
        Path temporary = databaseFolder.resolve("ip-intelligence.snapshot.tmp");
        try {
            String checksum = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8)));
            String content = SNAPSHOT_HEADER + "\n" + checksum + "\n" + data;
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, snapshotFile, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, snapshotFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void appendRecords(StringBuilder target, String category, List<String> records) {
        for (String record : records) target.append(category).append('|').append(record).append('\n');
    }

    private boolean shouldRefresh() {
        try {
            if (!Files.isRegularFile(snapshotFile)) return true;
            long refreshHours = Math.max(1L, getConfig().getLong("database.refresh-hours", 24L));
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(snapshotFile).toMillis();
            return age >= Math.min(TimeUnit.DAYS.toMillis(30), TimeUnit.HOURS.toMillis(refreshHours));
        } catch (Exception ignored) {
            return true;
        }
    }

    private void refreshDatabase() {
        try {
            Adapter.getAdapter().getLogger().info("Updating public IP intelligence feeds (player addresses are not transmitted).");
            // VPN feeds are primary. Optional feeds retain their last known-good
            // local copy if an upstream endpoint is temporarily unavailable.
            List<String> vpn4 = download(VPN_IPV4);
            List<String> vpn6 = download(VPN_IPV6);
            List<String> hosting4 = downloadOptional(HOSTING_IPV4, snapshot.hosting4, MIN_HOSTING_RANGES);
            List<String> hosting6 = downloadOptional(HOSTING_IPV6, snapshot.hosting6, 10);
            List<String> tor = downloadOptional(TOR_EXITS, snapshot.torAddresses, MIN_TOR_ADDRESSES);

            if (buildIndex(vpn4).size() < MIN_VPN_RANGES || buildIndex(vpn6).size() < 10) {
                throw new IOException("VPN IPv4/IPv6 feeds contained too few valid network ranges");
            }
            Snapshot candidate = createSnapshot(vpn4, vpn6, hosting4, hosting6, tor);
            if (candidate.vpn.size() < MIN_VPN_RANGES) {
                throw new IOException("VPN feeds contained too few valid network ranges");
            }
            if (candidate.hosting.size() < MIN_HOSTING_RANGES && !snapshot.hosting4.isEmpty()) {
                throw new IOException("Hosting feeds contained too few valid network ranges");
            }
            if (candidate.tor.size() < MIN_TOR_ADDRESSES && !snapshot.torAddresses.isEmpty()) {
                throw new IOException("Tor feed contained too few valid addresses");
            }

            // One checksummed file and one atomic rename prevent mixed generations
            // if the process stops while writing the database.
            writeSnapshot(vpn4, vpn6, hosting4, hosting6, tor);
            snapshot = candidate;
            Adapter.getAdapter().getLogger().info("Updated local IP intelligence: VPN=" + candidate.vpn.size()
                    + ", Tor exits=" + candidate.tor.size() + ", hosting=" + candidate.hosting.size() + " network ranges.");
        } catch (Exception failure) {
            Adapter.getAdapter().getLogger().warn("IP intelligence update failed; retaining the last known local database: "
                    + failure.getClass().getSimpleName());
        }
    }

    private List<String> downloadOptional(String source, List<String> previous, int minimumRanges) {
        try {
            List<String> downloaded = download(source);
            if (buildIndex(downloaded).size() < minimumRanges) {
                throw new IOException("Optional feed contains too few valid ranges");
            }
            return downloaded;
        } catch (IOException | RuntimeException failure) {
            Adapter.getAdapter().getLogger().warn("Optional IP feed unavailable or invalid; retaining last known-good data.");
            return previous;
        }
    }

    private List<String> download(String source) throws IOException {
        HttpsURLConnection connection = null;
        try {
            URL url = new URL(source);
            if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IOException("HTTPS is required");
            connection = (HttpsURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "text/plain");
            connection.setRequestProperty("User-Agent", "SourceAnticheatVolt-IP-Intelligence");
            if (connection.getResponseCode() != HttpsURLConnection.HTTP_OK) {
                throw new IOException("Feed returned HTTP " + connection.getResponseCode());
            }
            int length = connection.getContentLength();
            if (length > MAX_FEED_BYTES) throw new IOException("Feed exceeds size limit");
            List<String> lines = new ArrayList<>();
            int bytes = 0;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    bytes += line.getBytes(StandardCharsets.UTF_8).length + 1;
                    if (bytes > MAX_FEED_BYTES || lines.size() >= MAX_FEED_LINES) {
                        throw new IOException("Feed exceeds configured bounds");
                    }
                    String value = line.trim();
                    if (!value.isEmpty() && !value.startsWith("#")) lines.add(value);
                }
            }
            if (lines.isEmpty()) throw new IOException("Feed is empty");
            return lines;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @SafeVarargs
    private final IpRangeIndex buildIndex(List<String>... feeds) {
        IpRangeIndex index = new IpRangeIndex();
        for (List<String> feed : feeds) {
            for (String line : feed) {
                if (line == null || line.isBlank() || line.trim().startsWith("#")) continue;
                try {
                    index.add(line);
                } catch (RuntimeException malformed) {
                    throw new IllegalArgumentException("IP intelligence feed contains an invalid CIDR entry", malformed);
                }
            }
        }
        index.seal();
        return index;
    }

    private void manageVpn(LoginEvent event, VpnResult result) {
        boolean shouldKick = false, shouldBan = false;
        if (result.isVPN()) {
            shouldKick = getConfig().getBoolean("vpn.kick", true);
            shouldBan = getConfig().getBoolean("vpn.ban", false);
        }
        if (result.isProxy()) {
            shouldKick = getConfig().getBoolean("proxy.kick", true) || shouldKick;
            shouldBan = getConfig().getBoolean("proxy.ban", false) || shouldBan;
        }
        if (!shouldKick && !shouldBan) return;
        if (!automaticPunishmentsEnabled()) {
            Adapter.getAdapter().getLogger().info("Observed VPN/proxy reputation match for " + event.getName()
                    + "; automatic action is disabled by punishments.staged.enabled=false.");
            return;
        }

        String reason = getConfig().getString("message-reason", "Using VPN/Proxy is NOT allowed.");
        if (shouldBan) {
            String banTime = getConfig().getString("vpn.time", "3600");
            long duration = -1L;
            if (banTime != null && !banTime.isBlank()) {
                try {
                    duration = Math.multiplyExact(Long.parseLong(banTime.trim()), 1000L);
                    if (duration < 0) duration = -1L;
                } catch (NumberFormatException | ArithmeticException invalidDuration) {
                    Adapter.getAdapter().getLogger().warn("Invalid VPN sanction duration; using a permanent sanction.");
                }
            }
            BanManager.executeBan(Ban.active(event.getUUID(), reason, "Source AnticheatVolt",
                    SanctionnerType.CONSOLE, duration, result.isVPN() ? "VPN" : "Tor exit", result.getIp()));
        } else {
            event.setKickMessage(reason);
            event.setLoginResult(Result.KICK_OTHER);
            Player player = Adapter.getAdapter().getPlayer(event.getUUID());
            if (player != null) player.kick(reason);
        }
    }

    private static final class Snapshot {
        private final IpRangeIndex vpn;
        private final IpRangeIndex tor;
        private final IpRangeIndex hosting;
        private final List<String> vpn4;
        private final List<String> vpn6;
        private final List<String> hosting4;
        private final List<String> hosting6;
        private final List<String> torAddresses;

        private Snapshot(IpRangeIndex vpn, IpRangeIndex tor, IpRangeIndex hosting,
                List<String> vpn4, List<String> vpn6, List<String> hosting4,
                List<String> hosting6, List<String> torAddresses) {
            this.vpn = vpn;
            this.tor = tor;
            this.hosting = hosting;
            this.vpn4 = List.copyOf(vpn4);
            this.vpn6 = List.copyOf(vpn6);
            this.hosting4 = List.copyOf(hosting4);
            this.hosting6 = List.copyOf(hosting6);
            this.torAddresses = List.copyOf(torAddresses);
        }

        private static Snapshot empty() {
            IpRangeIndex emptyVpn = new IpRangeIndex();
            IpRangeIndex emptyTor = new IpRangeIndex();
            IpRangeIndex emptyHosting = new IpRangeIndex();
            emptyVpn.seal();
            emptyTor.seal();
            emptyHosting.seal();
            return new Snapshot(emptyVpn, emptyTor, emptyHosting,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                    Collections.emptyList(), Collections.emptyList());
        }
    }

    private static final class VpnResult {
        private final String ip;
        private final boolean vpn;
        private final boolean proxy;
        private final boolean hosting;

        private VpnResult(String ip, boolean vpn, boolean proxy, boolean hosting) {
            this.ip = ip;
            this.vpn = vpn;
            this.proxy = proxy;
            this.hosting = hosting;
        }

        private String getIp() { return ip; }
        private boolean isVPN() { return vpn; }
        private boolean isProxy() { return proxy; }
        @SuppressWarnings("unused")
        private boolean isHosting() { return hosting; }
    }
}
