# MEX Roadmap

Status of the full vision, kept honest. A checkbox is only marked complete when the code
exists **and** has been verified by a build plus the checks described in
`docs/TESTING.md`. Items marked `[~]` are implemented but not yet play-tested.

## Engineering foundation

- [x] Forge 1.16.5 / Java 8 / ForgeGradle 5.1 project configuration
- [x] Mod bootstrap and deferred registries (items, blocks, tiles, containers, entities)
- [x] CI build verified green (JDK 8, wrapper validation, asset validation, JAR verification)
- [x] Tag-triggered release publishing of the verified JAR (`v0.1.0` released)
- [ ] Client launch and dedicated-server smoke test
- [ ] Automated gameplay/integration test harness

## Gameplay systems

- [x] 13 weapon families across 11 materials, data-driven stats and behaviour
- [x] Combat: charged thrusts, cone hits, sprint momentum, armour pen, stagger, precision
      hits, cooldowns, exhaustion, durability, repair, enchantments
- [x] Lunge I–III with bounded propulsion
- [x] 13 legendary weapons with unique abilities and boss-gated drops
- [x] Ore blocks, additive world generation, loot tables and Forge tags
- [x] 9 functional machines with GUIs, persistence, heat-and-quality processing
- [x] 3D modular Weapon Assembly Station with rotating preview and live stats
- [x] Vaultling companion with `IItemHandler`-based storage and ownership safety
- [x] Traverse Rig grappling/zipline system with server-validated motion
- [x] Codex (weapons, materials, machines, creatures, bosses, places, quests, companions)
- [x] 22-quest progression with persistent per-player state and gated unlocks
- [x] 30 creatures with 8 distinct AI behaviours and biome spawns
- [x] 11 bosses with phases, mechanics and boss bars
- [x] 9 themed dungeon sites with loot tables, spawners and boss placement
- [x] Config files for worldgen, spawning, combat and all client effects
- [x] Capability-based inventory interop and optional integration detection

## Known gaps (see docs/KNOWN_ISSUES.md)

- [ ] Manual client play-test and balance pass
- [ ] Multiplayer / dedicated-server smoke test
- [ ] Multi-room dungeon layouts and an explorer's map item with dungeon markers
- [ ] Bespoke per-creature models and skeletal animation
- [x] Machine upgrade modules (5, one slot per machine)
- [ ] Multi-slot module rack and machine tier upgrades
- [ ] Custom audio assets (currently vanilla sound events)
- [ ] Vaultling per-chest deposit routing UI
- [~] Boomerang/javelin/throwing-knife flight visuals

## Next highest-value work

1. Run `./gradlew runClient` and `runServer` on a real Forge 1.16.5 install; fix whatever
   the first launch surfaces (registration order, GUI bounds, spawn rules).
2. Balance pass on weapon damage curves and boss health using recorded fight data.
3. Multi-room dungeon generation with a clearable objective and a Codex place marker.
4. Machine upgrade items and a research tree that gates higher-tier recipes.
