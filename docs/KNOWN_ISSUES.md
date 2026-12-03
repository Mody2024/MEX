# Known issues and open items

This file is deliberately blunt. MEX compiles into a valid Forge 1.16.5 JAR, and every system
in `docs/FEATURES.md` is implemented, but the following are real gaps. For what was executed
versus only inspected, see `docs/TESTING.md`; for the repair log of the current pass see
`docs/AUDIT_2026-12-02.md`.

## Verification gaps (the big ones)

- **No client play-test has ever been run.** No human has launched the game with this build,
  opened a GUI, watched an animation, fought a boss or opened a dungeon chest. Model shapes,
  animation timing, GUI spacing and sound mix are all unverified by eye and ear.
- **No dedicated-server run.** Gameplay is server-authoritative and client code is confined to
  `client/**`, but a real server process and a two-player session have not been exercised.
- **No world-generation soak test.** Dungeon generation is validated in code (full-footprint
  pre-check, refuses below y = 0) but has never been observed generating in a real world.
  Whether it generates often enough to be discoverable, how it interacts with caves and
  structures, and its chunk-generation cost are all unmeasured.
- **No automated gameplay tests.** The only executable checks are the pure-Java logic checks
  in `tools/logic_check` (weapon stats, material progression, heat model). Entity ticking,
  machine processing, loot rolls, quest completion and the Vaultling have no harness.
- **No save-compatibility test.** New NBT keys are additive and the Vaultling loader accepts
  old data by inspection, but an existing world from an earlier build has not been loaded.
- **No mod-compatibility run.** Lootr is the one mod integration this pass cared about (chests
  go through vanilla's static loot hook); JEI, Curios and others were not installed.

## Known limitations by system

- **Creature models** are nine hand-built procedural rigs (humanoid, quad, beast, brute,
  wraith, blob, maw, manta, tall), animated per family. They are genuinely distinct skeletons
  with jointed heads/jaws/limbs/wings/tails, but they are still low-poly box art built in code
  rather than forty sculpted, textured models with bespoke animation sets. Several archetypes
  share a family rig and differ by palette, skin and signature parts.
- **Entity skins** are 41 procedurally generated 64×64 sheets (plus a fallback). They are
  distinct per archetype and hand-designed per detail style, but they are generated art, not
  hand-painted textures.
- **Animation** covers gait, head tracking, jaw opening, attack swings, hurt recoil, hover and
  a death collapse. There are no per-boss attack animations, no ragdolls and no non-uniform
  "special move" timelines.
- **Dungeon discovery** is now geometric instead of guesswork: every room and corridor is
  roofed with its theme's own ceiling block and the Codex walks up to the first solid block.
  It is still unverified in a world, and the acquisition is *per theme*, so a player who
  stands in a Crypt learns about the Crypt and not the other ten. Nine themes spawn in the
  overworld, Hive and Ashforge in the Nether, Rift in the End.
- **Dungeon theme count**: the code has 11 `DungeonTheme` values (Rift Cavern and Astral were
  added so Rift Guardian and Astral Engine are reachable), but there are 9 distinct loot-table
  pairs — Rift Cavern shares the Rift table and Astral shares Crystal's. The two extra themes
  are places, not new loot.
- **Dungeons** are now three-stage (antechamber → great hall with two wings → boss arena) with
  carved doorways, arches, pillars, lighting and tiered chests, all at one Y level. Multi-floor
  layouts, vertical shafts, locked gates, and a structure-map item do not exist.
- **Vaultling**: storage, filters, protected items, capacity upgrades, Deposit Now / Collect
  Now, Sort, a capability for automation and a two-pane management UI exist. The grid is the
  whole vault (36 slots at pod level 3), so nothing is hidden — the dead `Page`/`getPage`
  plumbing was removed rather than wired up. Missing: per-chest deposit routing (the station
  pushes into every linked inventory in link order) and typed search (filters are set from the
  hovered slot). The Sort button merges and orders contents but deliberately keeps oversized
  automation stacks whole, so it can leave gaps on a nearly full vault.
- **No runtime proof for the Vaultling panel.** The geometry is now arithmetic (player
  inventory at y=112, title at y=100, panel 302×236 with its buttons below the stat block) and
  the slot's stack limit is clamped to the vault capacity, but the panel has still never been
  rendered.
- **Machine upgrades**: five modules exist (speed, heat, precision, efficiency, output) but a
  machine holds exactly one, with no multi-module rack.
- **Machine visuals**: running machines now emit server-side smoke, and near-overheated ones
  sparks. There is no custom particle type, no heat glow on the block, no animated texture.
  The client `particles` toggle has nothing to control yet, because nothing client-side emits
  MEX particles.
- **Traverse Rig**: the cable is a line strip with sag, drawn only for the player holding the
  rig. There are no anchor blocks in the world (the anchor is stored in the item's NBT), so a
  built zipline is a property of one rig rather than shared infrastructure, and other players
  do not see your line.
- **Balance is unmeasured.** Weapon damage/speed curves, boss health (220–420) and damage
  (13–20), spawn weights and loot weights are design values. The weapon curve was repaired
  this pass (heavier families no longer out-swing lighter ones), but nothing was play-tested.
- **Legendary abilities** use vanilla effects and radius queries. Chain lightning and quake are
  functional but visually plain; there is no custom particle arc or beam renderer.
- **Boomerang / javelin / throwing knife** return behaviour is a family profile plus projectile
  damage, not a bespoke flight-arc renderer.
- **Sounds** are now six MEX-owned, synthesised events for the Vaultling and station. Creatures
  still borrow vanilla family sounds (skeleton/wolf/ravager/phantom and so on) rather than
  having their own audio.
- **The Codex** has entries for materials, weapons, creatures, bosses, machines, companions,
  quests and eleven dungeon places. Dungeon entries unlock from standing inside a themed
  chamber; there is no structure locator, so discovery depends on the player finding one.
- **No in-world map markers** for dungeons or altar ruins.

## Deliberately not fixed this pass

- **A `MEX-jar` artifact and a content digest are published, but the artifact itself cannot be
  downloaded inside the build sandbox** (the blob endpoint returns EOF). Verification therefore
  goes through the run annotation and `SHA256SUMS.txt`, which are uploaded as `MEX-checksum`.
- **Byte-identical JARs are impossible** with ForgeGradle reobfuscation; the content digest is
  the contract and is stable across rebuilds of the same commit.
