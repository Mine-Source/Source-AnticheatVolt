# Changelog

## Unreleased

### Source AnticheatVolt rebrand
- Replaced the visible plugin identity and Paper, BungeeCord and Velocity metadata with Source AnticheatVolt.
- Moved bundled language and default configuration resources to `assets/sourceanticheatvolt` and renamed the translation bundles.
- Changed the plugin messaging channel to `sourcevolt:anticheatvolt`.
- Standardized the Paper command namespace on `/volt` and `/volt-*`; removed the old Negativity command aliases.
- Standardized default permission nodes on the `volt.*` namespace.
- Changed Velocity's data directory to `plugins/SourceAnticheatVolt` and removed the old BungeeNegativity folder migration.
- Registered the custom Paper-to-proxy messaging channel so the companion proxy can receive backend messages.
- Enforced Paper/Folia 1.21+ at startup and corrected runtime platform detection for Paper and Folia.
- Reused and cleanly removed packet listeners during shutdown, guarded malformed Forge mod-list packets, and handled offline Bungee player lookups safely.
- Updated Gradle project and artifact names and the CI ZIP package name.
- Disabled McLeaks and VPN/IP reputation checks by default because they contact third-party services.
- Removed the hardcoded developer UUID exemption, corrected McLeaks boolean response parsing, and prevented the certificate helper from disabling TLS verification.
- Preserved original attribution in `NOTICE.md`.

### Audit notes
- Detection algorithms remain the inherited implementation; this rebrand does not claim a physics-prediction rewrite.
- Packet capture still uses the existing Netty/NMS adapter layer. PacketEvents migration remains a separate engineering task.
- A live Paper/BungeeCord/Velocity server startup and in-game behavior still require runtime verification.
