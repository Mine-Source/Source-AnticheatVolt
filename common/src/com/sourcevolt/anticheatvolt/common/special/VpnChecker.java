package com.sourcevolt.anticheatvolt.common.special;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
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
    private static final AtomicBoolean REFRESH_IN_PROGRESS = new AtomicBoolean();
    private static volatile ScheduledTask refreshTask;

    private final Path databaseFolder = Adapter.getAdapter().getDataFolder().toPath().resolve("vpn-intelligence");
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
            IpRangeIndex vpn = indexFromFile("vpn-ipv4.txt", "vpn-ipv6.txt");
            IpRangeIndex hosting = indexFromFile("hosting-ipv4.txt", "hosting-ipv6.txt");
            IpRangeIndex tor = indexFromFile("tor-exits.txt");
            snapshot = new Snapshot(vpn, tor, hosting);
            Adapter.getAdapter().getLogger().info("Loaded local IP intelligence: VPN=" + vpn.size()
                    + ", Tor exits=" + tor.size() + ", hosting=" + hosting.size() + " network ranges.");
        } catch (Exception failure) {
            Adapter.getAdapter().getLogger().warn("Could not load local IP intelligence; VPN checks will fail open: "
                    + failure.getClass().getSimpleName());
        }
    }

    private IpRangeIndex indexFromFile(String... names) throws IOException {
        IpRangeIndex index = new IpRangeIndex();
        for (String name : names) {
            Path file = databaseFolder.resolve(name);
            if (!Files.isRegularFile(file) || Files.size(file) > MAX_FEED_BYTES) continue;
            index.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
        }
        index.seal();
        return index;
    }

    private boolean shouldRefresh() {
        try {
            Path marker = databaseFolder.resolve("last-successful-update");
            if (!Files.isRegularFile(marker)) return true;
            long refreshHours = Math.max(1L, getConfig().getLong("database.refresh-hours", 24L));
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(marker).toMillis();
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
            List<String> hosting4 = downloadOptional(HOSTING_IPV4, "hosting-ipv4.txt");
            List<String> hosting6 = downloadOptional(HOSTING_IPV6, "hosting-ipv6.txt");
            List<String> tor = downloadOptional(TOR_EXITS, "tor-exits.txt");

            IpRangeIndex vpnIndex = buildIndex(vpn4, vpn6);
            IpRangeIndex hostingIndex = buildIndex(hosting4, hosting6);
            IpRangeIndex torIndex = buildIndex(tor);
            if (vpnIndex.size() == 0) throw new IOException("VPN feeds contained no valid networks");

            writeFeed("vpn-ipv4.txt", vpn4);
            writeFeed("vpn-ipv6.txt", vpn6);
            writeFeed("hosting-ipv4.txt", hosting4);
            writeFeed("hosting-ipv6.txt", hosting6);
            writeFeed("tor-exits.txt", tor);
            Files.write(databaseFolder.resolve("last-successful-update"), Collections.singletonList(
                    "Updated from public community feeds; see IP_INTELLIGENCE.md"), StandardCharsets.UTF_8);
            snapshot = new Snapshot(vpnIndex, torIndex, hostingIndex);
            Adapter.getAdapter().getLogger().info("Updated local IP intelligence: VPN=" + vpnIndex.size()
                    + ", Tor exits=" + torIndex.size() + ", hosting=" + hostingIndex.size() + " network ranges.");
        } catch (Exception failure) {
            Adapter.getAdapter().getLogger().warn("IP intelligence update failed; retaining the last known local database: "
                    + failure.getClass().getSimpleName());
        }
    }

    private List<String> downloadOptional(String source, String localName) {
        try {
            return download(source);
        } catch (IOException failure) {
            Adapter.getAdapter().getLogger().warn("Optional IP feed unavailable; retaining " + localName + ".");
            try {
                Path cached = databaseFolder.resolve(localName);
                if (Files.isRegularFile(cached) && Files.size(cached) <= MAX_FEED_BYTES) {
                    return Files.readAllLines(cached, StandardCharsets.UTF_8);
                }
            } catch (IOException ignored) {
                // An unavailable optional source with no usable cache stays unknown.
            }
            return Collections.emptyList();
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
        for (List<String> feed : feeds) index.addAll(feed);
        index.seal();
        return index;
    }

    private void writeFeed(String name, List<String> lines) throws IOException {
        Path target = databaseFolder.resolve(name);
        Path temporary = databaseFolder.resolve(name + ".tmp");
        Files.write(temporary, lines, StandardCharsets.UTF_8);
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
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

        private Snapshot(IpRangeIndex vpn, IpRangeIndex tor, IpRangeIndex hosting) {
            this.vpn = vpn;
            this.tor = tor;
            this.hosting = hosting;
        }

        private static Snapshot empty() {
            IpRangeIndex emptyVpn = new IpRangeIndex();
            IpRangeIndex emptyTor = new IpRangeIndex();
            IpRangeIndex emptyHosting = new IpRangeIndex();
            emptyVpn.seal();
            emptyTor.seal();
            emptyHosting.seal();
            return new Snapshot(emptyVpn, emptyTor, emptyHosting);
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
