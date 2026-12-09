# Source AnticheatVolt

Anticheat for **Paper 1.21+** (Java 21), derived from Negativity 2.7.3 (see `NOTICE.md`).

## Status: phase 1 (modernization base)
- Modules kept: `common`, `spigot` (Paper) + integrations: LiteBans, AdvancedBan, ViaVersion, Floodgate, EssentialsX, WorldGuard 7.
- Removed: Bungee, Velocity, Fabric, Minestom, Sponge and dead integrations.
- Package: `com.sourcevolt.anticheatvolt`.
- Build: Gradle 8.12 wrapper, JDK 21, Paper API 1.21.11.

## Build
```
./gradlew build
```
Jar: `spigot/build/libs/AnticheatVoltPaper-<version>.jar`.
GitHub Actions (`.github/workflows/build.yml`) builds and uploads `AnticheatVolt.zip` as an artifact.

## Roadmap
See `ROADMAP.md`.
