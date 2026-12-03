# MEX Roadmap

Kept honest. `[x]` means the code exists **and** is covered by the checks in
`docs/TESTING.md` (asset validation, pure-Java logic checks, Gradle compile, reobfuscation
check, digest). `[~]` means implemented and compiled but **never observed at runtime** —
which is the state of every gameplay system in this mod, because no session has been played.
`[ ]` means not implemented.

## Engineering foundation

- [x] Forge 1.16.5 / Java 8 / ForgeGradle 5.1 project configuration
- [x] Mod bootstrap and deferred registries (items, blocks, tiles, containers, entities, sounds)
- [x] CI build verified green (JDK 8, wrapper validation, asset validation, logic checks, JAR verification)
- [x] Content digest published as a CI annotation (JARs are not byte-reproducible — see AUDIT)
- [x] Tag-triggered release publishing of the verified JAR
- [x] `tools/asset_check.py` — models, blockstates, lang keys, entity skins, sounds, loot tables
- [x] `tools/logic_check` — plain-Java harness for `WeaponStats` and `MachineHeat`
- [ ] Client launch and dedicated-server smoke test
- [ ] Automated in-game integration test (needs a running client/server, not just a compile)

## Gameplay systems

All of the following are implemented and compile. None has been play-tested. `[~]` is not a
compliment: it is the accurate label.

- [~] 13 weapon families × 10 craftable materials (130 weapons), data-driven stats
- [~] Grinder → assembler material path (per-material heads stamped with `MexMaterial`)
- [~] Combat: charged thrusts, cone hits, sprint momentum, armour pen, stagger, precision
      hits, cooldowns, exhaustion, durability, repair, enchantments
- [~] Lunge I–III with bounded propulsion
- [~] 13 legendary weapons with unique abilities and boss-gated drops
- [~] Ore blocks, additive world generation, loot tables and Forge tags
- [~] 9 functional machines with GUIs, persistence, heat-and-quality processing
- [~] 3D modular Weapon Assembly Station with rotating preview and live stats
- [~] Vaultling: live-inventory container, filters, protected items, sort, `IItemHandler`
- [~] Traverse Rig grappling/zipline system with server-validated motion
- [~] Codex with 7 categories and gameplay unlocks (incl. 11 dungeon place entries)
- [~] 22-quest progression with persistent per-player state and gated unlocks
- [~] 40 creatures with 8 AI behaviours, 9 rigs, 41 skins, biome spawns
- [~] 11 bosses with phases, mechanics and boss bars
- [~] 11 themed dungeon sites with tiered loot tables, spawners and boss placement
- [~] Config files for worldgen, spawning, combat and all client effects
- [~] Capability-based inventory interop and optional integration detection

## Known gaps (see docs/KNOWN_ISSUES.md)

- [ ] Manual client play-test and balance pass — the single biggest unknown
- [ ] Multiplayer / dedicated-server smoke test
- [ ] Explorer's map item with dungeon markers (dungeons exist; nothing points at them
      except surface ruins and the Codex hint text)
- [x] Machine upgrade modules (5, one slot per machine)
- [ ] Multi-slot module rack and machine tier upgrades
- [ ] Per-creature recorded audio (6 MEX sounds exist for Vaultling/station, creatures still
      use vanilla events)
- [ ] Vaultling per-chest deposit routing UI
- [~] Boomerang/javelin/throwing-knife flight visuals
- [ ] `AETHER` material implemented as content (id and stat factors only today)

## Next highest-value work

1. Run `./gradlew runClient` and `runServer` on a real Forge 1.16.5 install and fix what the
   first launch surfaces — registration order, GUI bounds, spawn rules, the Vaultling panel.
2. Balance pass on weapon damage curves and boss health using recorded fight data.
3. An in-game smoke script (place machine → grind a head → assemble a weapon → open the
   Vaultling → unlock a Codex entry) so "compiles" stops being the ceiling of evidence.
4. Dungeon discoverability: map markers and a clearable objective per theme.
