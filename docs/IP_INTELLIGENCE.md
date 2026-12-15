# Source IP Intelligence

SourceAnticheatVolt performs VPN, Tor-exit and hosting-range lookups locally. During a player login, the plugin does not submit the player's address to a reputation API.

## Data sources

The optional background updater downloads these public feeds over HTTPS:

| Category | Source |
| --- | --- |
| Known VPN ranges (IPv4/IPv6) | [X4BNet/lists_vpn](https://github.com/X4BNet/lists_vpn), `output/vpn/ipv4.txt` and `output/vpn/ipv6.txt` |
| Non-residential network ranges (IPv4/IPv6) | [X4BNet/lists_vpn](https://github.com/X4BNet/lists_vpn), `output/datacenter/ipv4.txt` and `output/datacenter/ipv6.txt` |
| Tor exit addresses | [Tor Project bulk exit list](https://check.torproject.org/torbulkexitlist) |

X4BNet's repository identifies its scripts, curated inputs and generated lists as MIT-licensed, while noting that upstream ASN database sources may carry their own licenses, including CC BY-SA 4.0. The updater consumes the published feeds at runtime and does not bundle or republish their contents. See the upstream [README and license notes](https://github.com/X4BNet/lists_vpn#license).

The Tor bulk exit list is used only to identify known Tor exit addresses. It is not a general HTTP/SOCKS proxy or VPN database. X4BNet's `output/datacenter` feed includes datacenter networks and VPN ranges that cannot be separated reliably; it is therefore treated only as a broad non-residential/hosting signal. This signal is informational and is never sufficient on its own to kick or ban a player. VPN and Tor matches remain separate categories.

## Runtime behavior

- Feed refresh runs asynchronously on a background worker, never on the login or server thread.
- Only fixed, source-controlled HTTPS URLs are contacted; redirects are disabled.
- Connection/read timeouts, response-size limits and line-count limits bound downloads.
- IPv4 and IPv6 CIDR ranges are normalized into merged address intervals for efficient local lookup.
- Each successful refresh is stored as one versioned snapshot containing VPN, hosting and Tor records. A SHA-256 checksum detects accidental corruption, and a temporary file is atomically renamed into place where the filesystem supports it; a partial refresh cannot mix generations. The checksum is an integrity check, not a cryptographic signature of the upstream publisher.
- A failed or unavailable primary VPN feed leaves the previous complete snapshot in place. Optional hosting and Tor feeds retain their last-known-good category data. Minimum record-count checks reject suspiciously short responses before replacement.
- The local snapshot is stored under the plugin data folder at `vpn-intelligence/ip-intelligence.snapshot`. Older per-feed files are read for one-time compatibility when no snapshot exists.
- Refresh defaults to once every 24 hours. It can be disabled with `database.auto-update: false`.
- The VPN Checker special itself remains disabled by default (`active: false`); administrators must explicitly enable it.
- VPN and Tor exit matches are separate from the broad non-residential network signal. The latter does not trigger sanctions. The Tor signal is the only proxy/anonymity category currently included; generic HTTP/SOCKS proxy coverage is not claimed.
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
