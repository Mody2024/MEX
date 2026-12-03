# MEX — Minecraft Expanded

**Made by Almuddaththir**

MEX is a Forge mod for **Minecraft Java 1.16.5** (Forge 36.2.39, Java 8). It adds a
deep weapon-crafting and combat system, nine working machines with a heat-and-quality
forging loop, a floating storage companion, a grapple rig, 40 creatures, 11 bosses,
11 themed dungeon sites, quest chains and an in-game Codex — designed to stay cheap
enough for low-end PCs.

Honesty first: everything below is implemented code and compiles into the shipped JAR,
and the build plus static/logic checks are green in CI — but **no session of the game has
been played with it**. `docs/TESTING.md` separates what was executed from what was only
inspected.

## What is in the mod

See **[docs/FEATURES.md](docs/FEATURES.md)** for the full implemented feature list, and
[docs/TESTING.md](docs/TESTING.md) for what has been verified and how.

At a glance:

| System | Content |
| --- | --- |
| Weapons | 13 families × 10 craftable materials (130 weapons) + 13 legendaries |
| Combat | Charged thrusts, sprint momentum, armour pen, stagger, precision hits, Lunge I–III |
| Machines | 9 functional machines, GUIs, heat/quality system, 3D Assembly Station preview |
| Companion | Vaultling floating storage, upgrades, filters, `IItemHandler` interop |
| Traversal | Traverse Rig grapple, swing, two-anchor ziplines, brake, range/cable upgrades, drawn cable |
| Creatures | 40 creatures with 8 AI behaviours, 9 rigs, 41 skins, biome spawns, spawn eggs |
| Bosses | 11 bosses with boss bars, phases, mechanics and legendary drops |
| World | Additive copper/tin/slag generation and 11 themed dungeon sites (9 loot pairs) |
| Progression | 22 quests (main/side/exploration/crafting/bounty/repeatable) + Codex |
| Platform | Forge capabilities, Forge tags, optional mod integration, config toggles |

## Build

Requirements: **JDK 8**, Gradle 7.3.3 via the included wrapper, Forge 36.2.39.

```bash
./gradlew clean build      # reobfuscated JAR in build/libs/
python3 tools/asset_check.py   # optional: verifies every model texture resolves
```

The produced `mex-<version>.jar` is the distributable mod. CI runs the same build on JDK 8
and refuses to publish anything that does not produce a valid reobfuscated JAR.

## Playing

1. Install Minecraft Forge 1.16.5 (36.2.39) and drop the JAR in `mods/`.
2. Craft a **Codex** to see progression, or place a **Weapon Foundry** and follow the
   `First Forge` quest chain in the Codex quests tab.
3. Configs are written to `config/mex-common.toml` and `config/mex-client.toml` on first
   launch. `vaultlingProtectItems`, `weaponTrails` (which also hides the rig cable) and
   `bossBars` are wired to their features; the `particles` switch is reserved for the
   cosmetic particle layer, which is not written yet.

## Reporting a bug

Include the MEX version, the `content-sha256` printed in the build summary (or the one in
the release `SHA256SUMS.txt`), the other mods in the instance, and the log. A bug that only
happens with a particular mod loaded is worth reporting as such — no compatibility
combination has been tested, so any information narrows a very large unknown.

## Development status

Everything listed in `docs/FEATURES.md` is implemented and compiles into the shipped JAR.
It has **not** been through a long manual play-test on a real client — see
[`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md) for the concrete open items. Bug reports
about specific interactions are welcome.

## Compatibility principles

- Forge capabilities and tags first; optional integrations must never become mandatory.
- Lootr dungeon support uses vanilla chest loot tables and has no mandatory Lootr dependency.
- Never assume every modded inventory or ore follows the same implementation.
- Keep server gameplay authoritative and client rendering optional.
- Avoid expensive per-tick scans and unnecessary particles.

## License

License decision pending project-owner confirmation. Do not redistribute this source or
binary under an assumed license.
