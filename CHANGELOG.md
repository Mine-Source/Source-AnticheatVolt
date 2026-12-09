# Changelog

## Unreleased

### Branding and compatibility
- Updated the Paper command surface with `/volt` while retaining the legacy `/negativity`, `/neg` and `/n` aliases.
- Added the `volt.*` permission group as a compatibility bridge to the existing `negativity.*` permissions.
- Updated Paper and Velocity metadata and project documentation to identify Source AnticheatVolt.
- Corrected Paper permission declarations and aligned kick/warn command checks with their dedicated permission nodes.
- Fixed warn command enablement to read the warn configuration and unregister only the warn command when disabled, using the same default as the command manager.
- Kept existing data/configuration resource names and detection behavior unchanged.
- Preserved extension discovery for both the new plugin identifiers and their legacy names.

### Platform compatibility and security
- Updated legacy Paper event and item APIs for the current Paper API.
- Added the Spigot snapshots repository required by the EssentialsX integration dependency graph.
- Excluded conflicting legacy Bukkit/Spigot API transitive artifacts from optional integrations so they compile against the project's Paper API.
- Removed the unsolicited startup check against the original Spigot resource; no automatic version-check request is made.
- Avoided downloading the optional MySQL JDBC driver on Velocity unless MySQL storage is explicitly enabled.
- Added checksum validation for cached and newly downloaded MySQL driver files, bounded network timeouts, and temporary-file handling.
- Made webhook queues and per-player cooldown state safe across event, scheduler and delivery threads; disconnect cleanup now removes only that player's queued messages.
- Snapshot player placeholders before asynchronous webhook delivery and apply bounded HTTP timeouts for Discord and Telegram requests.
- Corrected Telegram API success parsing.
- Replaced reflective Folia scheduler calls with Paper's typed global, entity and async scheduler APIs.
- Dispatched packet analysis, inventory refreshes, delayed alerts, fight cooldowns and packet-channel retries to each player's owning region; outbound packet copies are released if an entity retires before processing.

### Maintenance
- Added JUnit 5 coverage for semantic-version parsing, comparison and formatting.
- Documented the supported platform modules, build process, test command and compatibility policy.
- Preserved original attribution in `NOTICE.md`.
