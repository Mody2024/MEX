# MEX — Minecraft Expanded

**Made by Almuddaththir** · Minecraft **1.16.5** · Forge **36.2.39** · **Java 8**

MEX (Minecraft Expanded) is a full-featured combat, crafting, companion, traversal, and exploration mod for Minecraft 1.16.5.

## Core Systems

- **13 Weapon Families + 13 Legendaries** across 10 craftable materials (Wood, Flint, Stone, Copper, Bronze, Iron, Gold, Steel, Diamond, Netherite) plus Aether:
  - *Melee & Polearms:* Spear (charged thrust), Dagger, Rapier, Glaive, Halberd, War Pick, Battleaxe, Greatsword, Flail, Mace.
  - *Thrown:* Boomerang, Javelin, Throwing Knife.
  - *Mechanics:* reach, attack speed, stamina/exhaustion, sprint/fall momentum, armour penetration, stagger, lunge, dual-wielding off-hand follow-up, and per-family **Weapon Mastery** (levels 0–10).
- **9 Functional Machines:** Weapon Foundry, Precision Grinder, Assembly Station (component slots, live stats, rotating 3D preview), Tempering Furnace, Salvage Station, Rune Engraver, **Combat Testing Dummy** (real damage meter with 5-second DPS window, last/best hit, and mastery trickle), Advanced Alloy Smelter, and Material Processor.
- **Vaultling Companion:** tameable/upgradable storage companion (9 → 36 slots via `Vault Core`), slot filters, protected items, and smart per-chest routing when unloading into nearby `IItemHandler` inventories.
- **Traverse Rig:** 4 tiers of grappling, pulling, swinging, ziplining, and quick-reel traversal.
- **Worldgen, Creatures, Bosses, Codex & Quests:** additive Overworld/Nether ore generation, 9 dungeon themes, ~30 creatures, 11 bosses, 23 quests, and an in-game Codex.

## Building & Testing

```bash
./gradlew clean build
./gradlew test
python3 tools/asset_check.py
```

See `docs/FEATURES.md`, `docs/TESTING.md`, `docs/KNOWN_ISSUES.md`, and `docs/COMPATIBILITY.md` for details.
