# Changelog

All notable changes to MEX. This project is unreleased until a validated build is
published as a GitHub release.

## Unreleased — full systems implementation

### Weapons and combat
- 13 weapon families (spear, dagger, rapier, glaive, halberd, war pick, battleaxe,
  greatsword, flail, mace, boomerang, javelin, throwing knife) across 11 materials.
- Server-authoritative charged thrusts, forward-cone hit detection, per-family reach and
  arc, sprint momentum, armour penetration, stagger, precision hits, cooldowns, exhaustion.
- Lunge I–III enchantment with bounded forward propulsion.
- Dual wielding (one-handed off-hand follow-up at 40% damage) and per-family weapon mastery
  (10 ranks of damage, cooldown and exhaustion bonuses stored in world save data).
- Armour penetration rebalanced into a 9–75% spread (it previously saturated at the cap for
  nearly every weapon).
- 13 legendary weapons with unique abilities, lore, EPIC rarity and boss-gated drops.

### Machines
- 9 functional machines with inventories, GUIs, persistence, hopper capability support and
  contents dropping on break.
- Heat-and-quality forging loop with cold/optimal/overheated/perfect windows, quality rolls
  and scrap penalties.
- Assembly Station with component slots and a live 3D rotating weapon preview.
- 5 machine upgrade modules (Speed Coil, Heat Sink, Precision Lens, Efficiency Core,
  Output Expander) with real trade-offs, NBT persistence and loss-free swapping; a rack of
  three modules per machine.
- Solid-fuel model (per-tick burn, Forge fuel hook, per-machine fuel slot) and Forge
  Energy / RF input through `IEnergyStorage`.

### Companion and traversal
- Vaultling floating storage companion: owner binding, follow/home, upgradeable persistent
  inventory, filters, protected items, `IItemHandler` exposure, custom model and GUI.
- Traverse Rig: grapple anchors, pull, swing, ziplines between twin anchors, visible
  tether, cable tiers I–IV earned through use, safety brake from tier III, server-validated
  motion caps.

### Creatures, bosses and world
- 30 creatures with 8 distinct AI behaviours (melee, ranged projectiles, leaping, burrowing,
  summoning, tank, berserker, flyer), biome spawns and spawn eggs.
- 11 bosses with boss bars, phase thresholds, per-phase mechanics, damage caps and
  legendary drops.
- Additive copper/tin/deep-copper ore and Nether slag generation.
- 9 themed dungeon sites with their own palettes, loot tables, spawners and boss chance.

### Testing and CI
- 30 JUnit 4 unit tests over weapon stats, families, materials, machine heat and mastery.
- Separate build and test jobs, a zero-test guard, and CI failure reports that carry the
  compiler / Gradle / JUnit detail in a single annotation and issue body.

### Progression
- 23 quests across main story, side, exploration, crafting, boss bounty and repeatable
  bounty categories, with persistent per-player progress and gated unlocks.
- Codex entries for every weapon, material, machine, creature, boss, place, quest and
  companion, generated from the same data tables as the content.

### Platform
- `mex-common.toml` and `mex-client.toml` configs covering worldgen, spawning, combat,
  summon caps and all client effects.
- Forge tags for MEX materials/weapons and capability-based inventory interop plus optional
  integration detection (Iron Chests, Storage Drawers, Backpacks, Curios, Mekanism, Thermal).

### Tooling and CI
- `tools/gen_assets.py` (procedural textures, item/block models, blockstates),
  `tools/gen_recipes.py` (recipes, tags, loot tables) and `tools/asset_check.py`.
- CI validates assets before compiling, verifies the reobfuscated JAR, uploads the artifact,
  and publishes compile errors as annotations and `build-failure` issues.

### Earlier
- Gradle wrapper (7.3.3), `reobfJar` finalisation so the JAR runs outside the dev
  environment, wrapper validation, JAR content verification and JAR artifact upload.
- Fix: wood/flint/stone spear tiers had empty repair ingredients; repair suppliers are now
  lazily cached.
