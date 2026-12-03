# MEX — Feature List

Everything below is implemented Java/content in this repository and compiles into the
shipped JAR. Nothing here is a roadmap item. `docs/TESTING.md` records what has actually
been executed, `docs/KNOWN_ISSUES.md` records what is still wrong or unproven.

Counts are taken from the source tree and from `tools/asset_check.py`, not from memory.

## Weapons

**13 families** — spear, dagger, rapier, glaive, halberd, war pick, battleaxe, greatsword,
flail, mace, boomerang, javelin, throwing knife. Each family has its own reach, attack arc,
damage, speed, weight and knockback profile.

- **Materials (11 ids)** — wood, flint, stone, copper, bronze, iron, gold, steel, diamond,
  netherite, plus `AETHER` which exists as a material id only (no head recipe, no items yet).
  Ten of them are craftable; the matrix of families × craftable materials is **130 weapons**
  plus the 13 legendaries. Material factors drive damage, durability, speed, weight, armour
  penetration, enchantability, stagger and crit chance.
- **How you get a weapon** — the wood family has shaped recipes (63 recipe files in
  `data/mex/recipes`). Every other material is built in the **grinder → assembler** path:
  a per-material `weapon_head_<material>` grinding recipe stamps `MexMaterial` on the head
  (`MachineRecipeType.createOutput(quality, materialId)`, `MachineRecipes.metalFor`), and the
  assembly station reads the head's material (`TileAssembler.materialFromPath`) to build the
  weapon. Before this pass the head carried no material tag and only iron/steel heads existed,
  so ten materials were unreachable and every assembled weapon fell back to the preview one.
- **Combat mechanics** — server-authoritative charged thrust (5–22 tick charge), forward
  cone hit detection with per-family reach and arc, sprint momentum bonus, armour
  penetration, stagger, precision hits (accurate aim + high charge) on top of crit rolls,
  knockback scaled by weight, exhaustion cost and per-family attack cooldown. The material
  speed factor scales the swing cooldown monotonically (`0.75 + 0.25 × speed`, damped) instead
  of multiplying attack speed, which used to make steel halberds swing faster than daggers.
- **Lunge I–III** enchantment — bounded forward propulsion with a speed cap, stronger on
  successful hits, weaker on whiffs, plus exhaustion so it is not free movement.
- **Durability / repair / upgrades / enchanting** — per-material durability, repair with
  the matching ingot, enchantability scaling, dedicated enchantments.
- **13 legendary weapons** (`LegendaryWeapon`, `LegendaryWeaponItem`, `LegendaryLoot`) —
  unique names, lore, EPIC rarity, one always-on ability each (chain lightning, ember edge,
  bloodrush, everlasting, first strike, quake, binding, voidstep). Awarded by bosses
  (guaranteed on first kill, 12% on repeat kills).
- **Tags** — `mex:mex_weapons` plus `forge:ingots/*` and `forge:ores/*` for modded materials.

## Machines (9, all functional with GUIs and persistence)

Weapon Foundry, Precision Grinder, Weapon Assembly Station, Tempering Furnace, Salvage
Station, Rune Engraver, Combat Testing Dummy, Advanced Alloy Smelter, Material Processor.

- `TileMachineBase` provides the item handler capability, an `IIntArray` GUI data channel,
  progress/fuel/quality state, per-tick heat, NBT persistence, and `inputMaterialId()` so a
  recipe can know which metal is in the input slot.
- **Heat-and-quality system** (`MachineHeat`) — cold, warming, optimal, hot and overheated
  bands (max heat 1000: 0–249 / 250–449 / 450–780 / 781–920 / 921+). Output quality is rolled
  from the heat state with scrap and penalty outcomes when overheated. The class is plain Java
  with no Minecraft imports, which is why `tools/logic_check` can assert its behaviour in CI.
- **Assembly Station is a real 3D station** — component slots (head, shaft, grip, binding,
  balance weight, attachment), live recomputed stats, and a rotating 3D weapon preview
  rendered with `WeaponPreviewRenderer` (not a static image or a crafting table).
- **Machine upgrade modules** (`MachineUpgrade`, `MachineUpgradeItem`) — Speed Coil, Heat Sink,
  Precision Lens, Efficiency Core, Output Expander. One per machine, sneak-right-click removes
  it, replacing returns the old one, installed modules persist in NBT.
- Machines push their outputs through `IItemHandler`; breaking a machine drops its contents.

## Vaultling companion

Floating storage companion with UUID owner binding, follow/home/stay and deposit/collect
commands, and an inventory exposed as `IItemHandler` for hoppers and pipes.

- The container's slots **are** the entity inventory (a live `IInventory` view), so pickups,
  station deposits and automation appear in the GUI immediately and cannot be overwritten on
  close. The old shadow copy did exactly that.
- Per-slot **filters** (registered item id) and **protected items** (rejected by every insert
  path, not shift-clickable, marked gold in the grid).
- **Sort vault** — merges identical stacks up to the per-slot capacity and orders contents by
  item id, damage and count. Filtered slots keep their filter and claim a matching stack
  first; if the arrangement cannot be produced the vault is left untouched, so sorting can
  never lose items.
- Grid is four rows of nine. Slots past the current vault size draw sealed, and the slot's
  stack limit is clamped to the vault's per-slot capacity (9 at pod level 0, 36 at level 3)
  instead of vanilla's 64 — the container used to accept 64-stacks that the entity then
  truncated on write.
- Six MEX-synthesised sounds (`mex:vaultling.ambient|hurt|death|reject|deposit|link`) with
  subtitles, instead of every creature borrowing the zombie hurt sound.

## Traverse Rig

Grapple anchors with visible tether, pull, swing and zipline travel, range/cable upgrades,
twin anchors and safety braking. Motion is impulse-based with caps, so there is no
infinite-flight exploit, and every state change is validated on the server.

## Creatures (40 archetypes, including 11 bosses)

- **Roster** — 40 archetypes across Overworld surface, caves, Nether and End, including 11
  bosses, with individual stats, drops and biome assignments.
- **AI behaviours** (real implementations, not reskins): `MELEE`, `RANGED` (fires
  `MexBoltEntity` projectiles), `LEAPER` (pounce with windup and impulse), `BURROWER`
  (submerge, relocate, erupt), `SUMMONER` (capped summons with cooldown), `TANK`,
  `BERSERKER`, `FLYER`.
- **11 bosses** — Ironbound Warden, Hollow King, Broodmother, Astral Engine, Rootbound,
  Ashen Tyrant, Crystal Devourer, Drowned Sovereign, Rift Monarch, Rift Guardian, The First
  Smith. Server boss bar, archetype phase thresholds, per-phase mechanics (shockwaves,
  summons, heals, teleports, fire) and a per-hit damage cap.
- **Models and skins** — nine jointed rigs (humanoid, quad, beast, brute, wraith, blob, maw,
  manta, tall) with animated heads, jaws, arms, legs, wings, tails and capes, driven from
  entity state (gait, head tracking, jaw, attack swing, hurt recoil, hover bob, death
  collapse). 41 hand-designed 64×64 skins plus a neutral fallback; `asset_check` fails if an
  archetype or boss has no skin. Before this pass every creature rendered as the magenta
  missing-texture cube.
- Spawn eggs for every creature, custom tinted egg sprites, and biome spawn injection that
  respects dimension and the config spawn-weight multiplier.

## World generation

- Copper, tin and deep copper ore plus Nether slag, added **additively** to existing biome
  generation lists (no replacement of vanilla or modded features).
- **11 themed dungeon sites** (`DungeonTheme`) — Crypt, Forge, Hive, Rootway, Ashforge,
  Crystal, Drowned, Rift, Rift Cavern, Astral, Masterwork. Each is antechamber → great hall
  (with optional wings) → boss arena, with carved doorways, accent arches, corner pillars,
  ceiling lighting, a themed loot chest, a themed spawner and a chance of its themed boss.
  The whole footprint is validated before any block is placed and generation is refused at or
  below y = 0. Each theme declares its own dimension and its own ceiling block, and dungeons
  are placed by depth inside rock rather than on the surface.
- **Loot** — 9 themed base tables plus 9 `_elite` variants (18 chest tables), picked by
  dungeon tier. Chests stay vanilla loot-table chests, so Lootr's Forge 1.16.5 per-player
  container conversion works without a MEX dependency on Lootr.
- Every theme also appears in the Codex (`codex.mex.place.<theme>.title|body`), unlocked per
  theme by standing under that theme's own ceiling block in the theme's dimension.

## Quests and Codex

- **Quest system** — 22 quests across main story, side, exploration, crafting, boss bounties
  and repeatable bounties. Objectives are data (`CRAFT`, `KILL`, `MACHINE_USE`, `DISCOVER`,
  `BOSS`, `FORGE`, `CUSTOM`), progress persists per player, unlocks are gated on prerequisite
  quests, rewards include items and XP.
- **Codex** — 679 lang keys back categories for weapons, materials, machines, creatures,
  bosses, places, quests and companions. Creature, boss, place and quest entries are generated
  from the same enums the game uses, so they cannot drift from content. Unlocks are driven by
  gameplay: crafting, killing, machine use, dimension discovery, and standing in a dungeon.

## Compatibility, config, performance

- Capability-based inventory interop (`IItemHandler`), Forge tags for materials, and optional
  integration detection for Iron Chests, Storage Drawers, Backpacks, Curios, Mekanism, Thermal
  and Lootr. All integrations are optional; none is required.
- **Config** — `mex-common.toml` (ore/dungeon generation, creature spawning and weights, boss
  spawning, weapon durability, damage scale, lunge, summon cap) and `mex-client.toml`
  (particles, weapon trails, animated preview, preview refresh rate, boss bars). Every
  performance-relevant effect is toggleable.
- Server-only ticking for AI and machines; client code confined to `client/**` and guarded by
  client-only setup events.
