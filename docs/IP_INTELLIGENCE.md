# Source IP Intelligence

SourceAnticheatVolt performs VPN, Tor-exit and hosting-range lookups locally. During a player login, the plugin does not submit the player's address to a reputation API.

## Data sources

The optional background updater downloads these public feeds over HTTPS:

| Category | Source |
| --- | --- |
| Known VPN ranges (IPv4/IPv6) | [X4BNet/lists_vpn](https://github.com/X4BNet/lists_vpn), `output/vpn/ipv4.txt` and `output/vpn/ipv6.txt` |
| Hosting/datacenter ranges (IPv4/IPv6) | [X4BNet/lists_vpn](https://github.com/X4BNet/lists_vpn), `output/datacenter/ipv4.txt` and `output/datacenter/ipv6.txt` |
| Tor exit addresses | [Tor Project bulk exit list](https://check.torproject.org/torbulkexitlist) |

X4BNet's repository identifies its scripts, curated inputs and generated lists as MIT-licensed, while noting that upstream ASN database sources may carry their own licenses, including CC BY-SA 4.0. The updater consumes the published feeds at runtime and does not bundle or republish their contents. See the upstream [README and license notes](https://github.com/X4BNet/lists_vpn#license).

The Tor bulk exit list is used only to identify known Tor exit addresses. It is not a general proxy/VPN database. Hosting/datacenter membership is informational and is never sufficient on its own to kick or ban a player.

## Runtime behavior

- Feed refresh runs asynchronously on a background worker, never on the login or server thread.
- Only fixed, source-controlled HTTPS URLs are contacted; redirects are disabled.
- Connection/read timeouts, response-size limits and line-count limits bound downloads.
- IPv4 and IPv6 CIDR ranges are normalized into merged address intervals for efficient local lookup.
- Downloads are validated before replacing the last-known-good files. Replacement uses temporary files and atomic moves where supported.
- A failed or unavailable feed leaves the previous local database in place. An empty/invalid VPN feed cannot replace a populated database.
- The local files are stored under the plugin data folder in `vpn-intelligence/`.
- Refresh defaults to once every 24 hours. It can be disabled with `database.auto-update: false`.
- The VPN Checker special itself remains disabled by default (`active: false`); administrators must explicitly enable it.
- VPN and Tor exit matches are separate from hosting matches. Hosting matches do not trigger sanctions.
- A match is a reputation signal, not proof of malicious behavior. Automatic bans remain disabled by default.

## Configuration

In `modules/special/vpn-checker.yml`:

```yaml
active: false
database:
  enabled: true
  auto-update: true
  refresh-hours: 24
proxy:
  kick: true
  ban: false
vpn:
  kick: true
  ban: false
```

Set `database.auto-update: false` to use only previously downloaded local files. If no local feed has been installed yet, lookups safely return unknown until an administrator restores or updates the database.
