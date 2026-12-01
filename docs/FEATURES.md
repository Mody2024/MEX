# MEX — Feature List

Everything below is implemented Java/content in this repository and compiles into the
shipped JAR. Nothing in this list is a roadmap item. See `docs/TESTING.md` for what has
been verified and how, and `docs/KNOWN_ISSUES.md` for open problems.

## Weapons

**13 families** — spear, dagger, rapier, glaive, halberd, war pick, battleaxe, greatsword,
flail, mace, boomerang, javelin, throwing knife. Each family has its own reach, attack arc,
damage, speed, weight and knockback profile.

- **Materials (11)** — wood, flint, stone, copper, bronze, iron, gold, steel, diamond,
  netherite, plus `AETHER` reserved for future MEX alloys. Material factors drive damage,
  durability, speed, weight, armour penetration, enchantability, stagger and crit chance.
- **Combat mechanics** — server-authoritative charged thrust (5–22 tick charge), forward
  cone hit detection with per-family reach and arc, sprint momentum bonus, armour
  penetration, stagger, precision hits (accurate aim + high charge) on top of crit rolls,
  knockback scaled by weight, exhaustion cost and per-family attack cooldown.
- **Lunge I–III** enchantment — bounded forward propulsion with a speed cap, stronger on
  successful hits, weaker on whiffs, plus exhaustion so it is not free movement.
- **Durability / repair / upgrades / enchanting** — per-material durability, repair with
  the matching ingot, enchantability scaling, and dedicated enchantments.
- **13 legendary weapons** (`LegendaryWeapon`, `LegendaryWeaponItem`, `LegendaryLoot`) —
  unique names, lore, EPIC rarity and one always-on ability each: chain lightning, ember
  edge, bloodrush, everlasting, first strike, quake, binding, voidstep. Awarded by bosses
  (guaranteed on first kill, 12% on repeat kills).
- **Dual wielding** — a one-handed weapon in the off-hand follows the main-hand strike with
  a 40% damage follow-up; two-handed families cannot be dual wielded.
- **Weapon mastery** — every weapon family earns XP from hits, off-hand follow-ups and kills
  (bosses count five-fold). Ten ranks, each giving +3% damage, −1.5% cooldown and −2%
  exhaustion. Progress is stored per player in world save data, so it survives death and is
  the same for everyone on a server.
- **Tags** — `mex:mex_weapons` plus `forge:ingots/*` and `forge:ores/*` for modded
  materials.

## Machines (9, all functional with GUIs and persistence)

Weapon Foundry, Precision Grinder, Weapon Assembly Station, Tempering Furnace, Salvage
Station, Rune Engraver, Combat Testing Dummy, Advanced Alloy Smelter, Material Processor.

- Common `TileMachineBase` provides the item handler capability, an `IIntArray` GUI data
  channel, progress/fuel/quality state, per-tick heat, and NBT persistence. Containers track
  the int array on both sides and the client screen resolves its tile from the synced block
  position, so GUIs open on dedicated servers as well as in single player.
- **Fuel and energy** — solid fuel burns per tick (coal 200 t, charcoal 200 t, coke 320 t,
  blaze powder 120 t, coal block 1800 t) with any-mod fuel accepted through the Forge
  `isFuelItem` hook; each machine has a dedicated fuel slot (the Assembly Station is
  hand-powered). Machines also accept Forge Energy / RF through `IEnergyStorage` and use it
  instead of fuel when available.
- **Heat-and-quality system** (`MachineHeat`) — too cold, optimal, overheated and perfect
  timing windows; output quality is rolled from the heat state, with scrap and penalty
  outcomes when overheated.
- **Assembly Station is a real 3D station** — component slots (head, shaft, grip, binding,
  balance weight, attachment), live recomputed stats, and a rotating 3D weapon preview
  rendered with `WeaponPreviewRenderer` (not a static image or a crafting table).
- **Machine upgrade modules** (`MachineUpgrade`, `MachineUpgradeItem`) — Speed Coil, Heat
  Sink, Precision Lens, Efficiency Core (−30% fuel) and Output Expander (+25% output). Each
  has a real trade-off; a machine holds up to **three different modules** (duplicates are
  refused), sneak-right-click removes the newest, and every removal hands the module back, so
  nothing is ever lost. Installed modules persist in NBT.
- **Combat Testing Dummy is a working damage meter** — striking it (left click with any MEX
  weapon, or a charged thrust into it) resolves the hit through the same roll as a real
  strike, and the dummy reports last hit, DPS over a five-second window, hit count and best
  hit on the action bar, lights up and plays feedback. Right click repeats the readout,
  sneak + right click resets it, sneak + mine picks it up. Practice teaches mastery at a
  trickle so it cannot be farmed.
- Machines push their outputs through `IItemHandler`, so hoppers and other mods' pipes work.
- Breaking a machine drops its contents.

## Vaultling companion

Floating storage companion with owner binding, follow/home behaviour, an upgradeable
persistent inventory exposed as `IItemHandler`, filter and protected-item handling, and a
dedicated container + screen. Ownership is stored by UUID so multiplayer servers cannot
hand one player's storage to another.

## Traverse Rig

Grapple anchors with visible tether, pull, swing and zipline travel, cable tiers I–IV,
twin anchors and safety braking. Right click a block to anchor and reel in; sneak-right-click
a second block to string a zipline between the two and ride it. The cable wears with use and
reinforces itself into the next tier every 20 reinforcement points (reach 26 → 50 blocks,
reel cap 1.35 → 1.95); from tier III releasing mid-air engages a safety brake that bleeds
off fall speed. Motion is impulse-based with caps, so there is no infinite-flight exploit,
and every state change is validated on the server.

## Creatures (30) and bosses (11)

- **Roster** — 30 distinct creatures across Overworld surface, caves, Nether and End, with
  individual stats, silhouettes, palettes, drops and biome assignments.
- **AI behaviours** (all real implementations, not reskins): `MELEE`, `RANGED` (fires
  `MexBoltEntity` projectiles), `LEAPER` (pounce with windup and impulse), `BURROWER`
  (submerge, relocate, erupt), `SUMMONER` (capped summons with cooldown), `TANK`,
  `BERSERKER`, `FLYER`.
- **11 bosses** — Ironbound Warden, Hollow King, Broodmother, Astral Engine, Rootbound,
  Ashen Tyrant, Crystal Devourer, Drowned Sovereign, Rift Monarch, Rift Guardian, and The
  First Smith. Each has a server boss bar, archetype-defined phase thresholds, per-phase
  mechanics (shockwaves, summons, heals, teleports, fire), and a per-hit damage cap so
  fights cannot be skipped.
- Spawn eggs for every creature, custom tinted egg sprites, and biome spawn injection that
  respects dimension and the config spawn-weight multiplier.

## World generation

- Copper, tin and deep copper ore plus Nether slag, added **additively** to existing biome
  generation lists (no replacement of vanilla or modded features).
- **9 themed dungeon sites** — Crypt, Forge, Hive, Rootway, Ashforge, Crystal, Drowned,
  Rift, Masterwork. Each builds a real room (walls, floor, pillars, air volume), a loot
  chest with its own loot table, a themed spawner, and a chance of a themed boss.

## Quests and Codex

- **Quest system** — 23 quests across main story, side, exploration, crafting, boss
  bounties and repeatable bounties, including a mastery track that asks the player to reach
  rank 5 with any weapon family. Objectives are data (`CRAFT`, `KILL`, `MACHINE_USE`,
  `DISCOVER`, `BOSS`, `FORGE`, `CUSTOM`), progress persists per player, unlocks are gated
  on prerequisite quests, rewards include items and XP.
- **Codex** — categories for weapons, materials, machines, creatures, bosses, places,
  quests and companions. Creature, boss and quest entries are generated from the same data
  tables the game uses, so they cannot drift from content. Unlocks are driven by gameplay:
  crafting, killing, machine use, and dimension discovery.

## Compatibility, config, performance

- Capability-based inventory interop (`IItemHandler`), Forge tags for materials, and
  optional-integration detection for Iron Chests, Storage Drawers, Backpacks, Curios,
  Mekanism and Thermal. All integrations are optional; none is required.
- **Config** — `mex-common.toml` (ore/dungeon generation, creature spawning and weights,
  boss spawning, weapon durability, damage scale, lunge, summon cap) and
  `mex-client.toml` (particles, weapon trails, animated preview, preview refresh rate,
  boss bars). Every performance-relevant effect is toggleable.
- Low-poly entity rendering from a shared vertex-coloured model (no per-mob baked models),
  server-only ticking for AI and machines, and cheap `metadata`-free client rendering.
- Dedicated-server safe: all gameplay resolution is server-authoritative and client code is
  confined to `client/**` and guarded by client-only setup events.

## Testing

- 30 JUnit 4 tests over the gameplay maths (weapon stat matrix, family/material tables,
  machine heat, mastery curve) run on every push, with a zero-test guard so an empty test
  run cannot pass.
- CI regenerates every procedural asset and fails on drift, validates models, textures, lang
  keys, recipes and tags with `tools/asset_check.py`, and verifies the JAR is a reobfuscated
  Forge mod that actually contains the content.
- See `docs/TESTING.md` for exactly what has and has not been executed.
