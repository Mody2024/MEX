# Compatibility policy and tested scope

MEX targets Forge 1.16.5 (36.2.39). Integration is capability- and tag-based, and every
integration is additive: removing a mod MEX mentions must never break MEX.

## Implemented integration points

| Area | Mechanism | Behaviour without the other mod |
| --- | --- | --- |
| MEX inventories (machines, Vaultling) | Forge `IItemHandler` capability | Works standalone; hoppers and pipes from any mod work through the capability. |
| Materials | Forge tags: `forge:ingots/copper`, `forge:ingots/tin`, `forge:ingots/bronze`, `forge:ingots/steel`, `forge:ores/copper`, `forge:ores/tin`, `forge:nuggets/*`, `forge:raw_materials/*`, `forge:storage_blocks/*` | Provides its own entries; other mods' ores and ingots tagged the same way are accepted by recipes that use tags. |
| MEX weapons | `mex:mex_weapons` item tag plus `mex:machines` block tag | Used for datapack/progression queries without hardcoding lists. |
| Lootr dungeon loot | Vanilla `minecraft:chest` with a MEX loot-table resource location assigned to its `ChestTileEntity` | Without Lootr, vanilla chest loot generation works normally. With Lootr 1.16.5, its vanilla randomizable-chest conversion can provide per-player loot without MEX linking against Lootr classes. |
| Mod detection | `ModList.get().isLoaded(...)` behind try/catch (`MexCompat`) | Detection failure is treated as "not installed". |

## Optional mods probed for

Iron Chests (`ironchest`), Storage Drawers (`storagedrawers`), Curios (`curios`),
Backpacks (`backpack`), Sophisticated Backpacks (`sophisticatedbackpacks`),
Mekanism (`mekanism`), Thermal (`thermal`), and Lootr (`lootr`).

Lootr support is intentionally data-driven. MEX dungeon generation uses vanilla chest
blocks and assigns the themed MEX loot table directly to the chest tile entity. This is
the supported integration path for Lootr's 1.16.5 conversion of vanilla randomizable
chests; MEX does not call Lootr internals or require Lootr to load. Lootr itself must be
installed on both the client and server, as required by Lootr.

The presence scan is informational; it does **not** prove a particular third-party mod
version has been tested in a running game. No version-specific compatibility claim is
made until that combination has been tested.

## Rules the code follows

- Never require another mod to start or to load a world.
- Never replace another mod's registered content or biome generation; worldgen is additive.
- Never assume a modded inventory or ore follows one implementation — go through
  capabilities and tags.
- Skip safely when an optional mod is missing.

## Energy

MEX machines run on solid fuel and heat, not FE/RF. There is no FE dependency and no
FE-powered machine, so MEX neither requires nor conflicts with energy mods.
