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
- **Tags** — `mex:mex_weapons` plus `forge:ingots/*` and `forge:ores/*` for modded
  materials.

## Machines (9, all functional with GUIs and persistence)

Weapon Foundry, Precision Grinder, Weapon Assembly Station, Tempering Furnace, Salvage
Station, Rune Engraver, Combat Testing Dummy, Advanced Alloy Smelter, Material Processor.

- Common `TileMachineBase` provides the item handler capability, an `IIntArray` GUI data
  channel, progress/fuel/quality state, per-tick heat, and NBT persistence.
- **Heat-and-quality system** (`MachineHeat`) — too cold, optimal, overheated and perfect
  timing windows; output quality is rolled from the heat state, with scrap and penalty
  outcomes when overheated.
- **Assembly Station is a real 3D station** — component slots (head, shaft, grip, binding,
  balance weight, attachment), live recomputed stats, and a rotating 3D weapon preview
  rendered with `WeaponPreviewRenderer` (not a static image or a crafting table).
- **Machine upgrade modules** (`MachineUpgrade`, `MachineUpgradeItem`) — Speed Coil, Heat
  Sink, Precision Lens, Efficiency Core and Output Expander. Each has a real trade-off,
  one fits per machine, sneak-right-click removes it, and replacing a module returns the
  old one, so nothing is ever lost. Installed modules persist in NBT.
- Machines push their outputs through `IItemHandler`, so hoppers and other mods' pipes work.
- Breaking a machine drops its contents.

## Vaultling companion

Floating storage companion with owner binding, follow/home behaviour, an upgradeable
persistent inventory exposed as `IItemHandler`, filter and protected-item handling, and a
dedicated container + screen. Ownership is stored by UUID so multiplayer servers cannot
hand one player's storage to another.

## Traverse Rig

Grapple anchors with visible tether, pull, swing and zipline travel, range/cable upgrades,
twin anchors and safety braking. Motion is impulse-based with caps, so there is no
infinite-flight exploit, and every state change is validated on the server.

## Creatures (40 archetypes, including 11 bosses)

- **Roster** — 40 archetypes across Overworld surface, caves, Nether and End, including 11
  bosses, with individual stats, procedural silhouettes, palettes, drops and biome assignments.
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
  Rift, Masterwork. Each builds a central vault with two or three connected side chambers,
  corridors, themed walls/floors, a loot chest with its own loot table, a themed spawner,
  and a chance of a themed boss.
- Dungeon chests remain vanilla loot-table chests, so Lootr's Forge 1.16.5 per-player
  container conversion can preserve MEX's themed loot tables without a mandatory MEX
  dependency on Lootr.

## Quests and Codex

- **Quest system** — 22 quests across main story, side, exploration, crafting, boss
  bounties and repeatable bounties. Objectives are data (`CRAFT`, `KILL`, `MACHINE_USE`,
  `DISCOVER`, `BOSS`, `FORGE`, `CUSTOM`), progress persists per player, unlocks are gated
  on prerequisite quests, rewards include items and XP.
- **Codex** — categories for weapons, materials, machines, creatures, bosses, places,
  quests and companions. Creature, boss and quest entries are generated from the same data
  tables the game uses, so they cannot drift from content. Unlocks are driven by gameplay:
  crafting, killing, machine use, and dimension discovery.

## Compatibility, config, performance

- Capability-based inventory interop (`IItemHandler`), Forge tags for materials, and
  optional-integration detection for Iron Chests, Storage Drawers, Backpacks, Curios,
  Mekanism, Thermal and Lootr. All integrations are optional; none is required.
- **Config** — `mex-common.toml` (ore/dungeon generation, creature spawning and weights,
  boss spawning, weapon durability, damage scale, lunge, summon cap) and
  `mex-client.toml` (particles, weapon trails, animated preview, preview refresh rate,
  boss bars). Every performance-relevant effect is toggleable.
- Low-poly entity rendering from a shared vertex-coloured procedural model with archetype-specific
  silhouette details and body-family gait animation (no per-mob baked models). All 40 creature
  and boss archetypes have individually generated 64x64 palette/pattern textures, generated
  deterministically during CI. Server-only ticking for AI and machines keeps client rendering cheap.
- Dedicated-server safe: all gameplay resolution is server-authoritative and client code is
  confined to `client/**` and guarded by client-only setup events.
