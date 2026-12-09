# Roadmap

1. **Base (done in code, pending first CI build):** Java 21, Paper API 1.21.11, only Paper platform, rename to AnticheatVolt, CI.
2. **Fix compile errors from API jump 1.13 -> 1.21** (expected on first CI run: Material/Sound/Particle/PotionEffectType changes).
3. **Branding pass:** rename classes (`SpigotNegativity`, `NegativityPlayer`...), commands/permissions (`negativity.*` -> `volt.*`), messages, config.
4. **Version layer:** drop NMS adapters <= 1.20 and reflection; use Paper API + PacketEvents.
5. **Movement checks:** rewrite Fly / Speed / NoFall with physics simulation (prediction) + unit tests.
6. **Combat checks:** Reach, KillAura/ForceField, AutoClick, Scaffold, Timer.
7. **Volt extras:** GUI panel, database, webhook alerts.
