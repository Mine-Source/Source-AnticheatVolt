# Source AnticheatVolt

Source AnticheatVolt is a server-side anti-cheat for **Paper 1.21+** and **Java 21**, with companion proxy modules for **BungeeCord** and **Velocity**.

## Supported platforms

| Component | Support |
| --- | --- |
| Minecraft server | Paper 1.21+ |
| Java | 21 |
| Proxies | BungeeCord and Velocity |
| Build system | Gradle wrapper |
| Paper scheduler | Paper and Folia scheduler APIs |

Older server versions and other server platforms are not supported.

## Project modules

- `common`: shared API, checks, configuration, storage and proxy messaging.
- `spigot`: Paper integration, commands, events and platform adapters.
- `bungee`: BungeeCord companion.
- `velocity`: Velocity companion.
- `common:integrations:litebans` and `common:integrations:advancedban`: optional punishment integrations.
- `common:integrations:viaversion` and `common:integrations:floodgate`: optional compatibility integrations.
- `spigot:integrations:essentials` and `spigot:integrations:worldguardv7`: optional Paper integrations.

Optional integrations are used only when their corresponding plugin is installed.

## Installation

1. Download the Paper jar and place it in the server's `plugins` directory.
2. Start Paper once to generate `plugins/SourceAnticheatVolt/`.
3. Configure the checks in the generated `modules/` directory and review `config.yml` and `bans.yml`.
4. If using a proxy, install the matching BungeeCord or Velocity companion jar on the proxy. Install the Paper jar on each backend that should run detections.
5. Restart the server/proxy after changing configuration.

Do not install both proxy companions on the same proxy. Use the companion matching the proxy software.

## Commands

The main command is `/volt`. Moderation commands use the Source AnticheatVolt namespace:

- `/volt-report`
- `/volt-ban` and `/volt-unban`
- `/volt-kick`
- `/volt-mod`
- `/volt-lang`
- `/volt-clearchat` and `/volt-lockchat`
- `/volt-warn`

The proxy command is `/volt`.

## Permissions

- `volt.*`: administrator permission group.
- `volt.admin`: administrative command access.
- `volt.alert`: receive detection alerts.
- `volt.check`: inspect checks.
- `volt.managecheat`: manage checks.
- `volt.report`, `volt.ban`, `volt.unban`, `volt.kick`, `volt.warn`: moderation actions.
- `volt.bypass.all` and `volt.bypass.<check>`: detection bypass permissions.

Additional per-feature permissions are documented in the generated `config.yml`.

## Configuration and storage

- Main configuration: `plugins/SourceAnticheatVolt/config.yml`
- Ban configuration: `plugins/SourceAnticheatVolt/bans.yml`
- Warning configuration: `plugins/SourceAnticheatVolt/warns.yml`
- Detection modules: `plugins/SourceAnticheatVolt/modules/`
- Language files: `plugins/SourceAnticheatVolt/lang/`

Back up the complete plugin data folder before updating. The bundled configuration resources live in `common/resources/assets/sourceanticheatvolt`; detection-specific settings live in `common/resources/modules`.

## Build and tests

Use JDK 21 and the included Gradle wrapper:

```bash
./gradlew clean build
```

Windows:

```powershell
.\gradlew.bat clean build
```

Run shared unit tests with:

```bash
./gradlew :common:test
```

GitHub Actions builds all modules and packages `SourceAnticheatVolt.zip` with the Paper, BungeeCord and Velocity jars, this README and `NOTICE.md`.

## Runtime verification

A successful CI build does not replace a live-server test. Verify startup on the exact Paper build you use, then test alerts, movement checks, combat checks, proxy messaging and each enabled punishment integration. Test Folia separately if you deploy on Folia.

## Privacy and network behavior

The project does not include telemetry. Webhooks, database connections and optional integrations perform network operations only when configured by the administrator. The McLeaks and VPN/IP reputation checks are disabled by default; enabling either check sends the relevant player UUID or IP address to its external service. MySQL driver retrieval is conditional on MySQL storage being enabled.

## Credits and licensing

Source AnticheatVolt preserves the original authorship and license notices. See [NOTICE.md](NOTICE.md).
