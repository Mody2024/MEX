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
- **No automated gameplay tests.** The executable checks are the pure-Java logic checks in
  `tools/logic_check`, which now cover weapon stats, material progression, the heat model,
  vanilla enchantment damage, Momentum/Tidal/Counter/Skydive maths, the elytra dive caps, the
  re-forge rules, boss telegraph data for all eleven bosses and the Vaultling capacity curve.
  Entity ticking, machine processing, loot rolls, quest completion, GUI rendering and a live
  Vaultling transfer still have no harness, because none of them can run without a game.
- **No save-compatibility test.** New NBT keys are additive and the Vaultling loader accepts
  old data by inspection, but an existing world from an earlier build has not been loaded.
- **No mod-compatibility run.** Chests go through vanilla's static loot hook, which is what
  lets Lootr convert them into per-player loot, and MEX now *refuses* to link a per-player loot
  container to a Vault Station (so automation can never duplicate or leak Lootr loot). That
  refusal is by tile-class name and has never been exercised against a real Lootr install, so
  it is documented as unverified rather than claimed. JEI, Curios and others were not
  installed either.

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
  whole vault (36 slots at pod level 3), so nothing is hidden. Per-chest deposit routing now
  exists (each link carries an item filter in NBT, set from the Vault Linker's route mode), and
  linking reports every failure (no station selected, station missing, container unloaded, no
  inventory, link limit, per-player loot container). What is still missing: typing an item id
  by hand (a filter is copied from the offhand item), and any way to set a link's
  deposit/collect flags from the GUI — the fields persist and are honoured, but only the filter
  is reachable in play. The Sort button merges and orders contents but deliberately keeps
  oversized automation stacks whole, so it can leave gaps on a nearly full vault.
- **No runtime proof for the Vaultling panel.** The geometry is now arithmetic (player
  inventory at y=112, title at y=100, panel 302×236 with its buttons below the stat block) and
  the slot's stack limit is clamped to the vault capacity, but the panel has still never been
  rendered.
- **Machine upgrades**: five modules exist (speed, heat, precision, efficiency, output) but a
  machine holds exactly one, with no multi-module rack.
- **Tempering Furnace**: the re-forge is real (weapon + target-tier metal + fuel → the same
  weapon one tier higher, with enchantments, name, lore, quality and wear carried across NBT).
  Limits: it moves at most three times, cannot reach Gold/Aether (gold is a side-grade), and
  refuses legendary weapons so a legendary can never lose its identity. The GUI shows the four
  slots but has no dedicated "why was this refused" panel; refusals are sent to chat.
- **Weapon models**: all 13 families now have four-part held-out geometry (blade, head, guard,
  pommel) with per-family silhouettes and separate long-weapon/short-blade grips. They are
  still box extrusions over each weapon's existing texture, generated by
  `tools/generate_weapon_models.py` — not sculpted models — and the in-hand result has not been
  seen in a client. Spears previously had bespoke geometry; all families now share the same
  generator, so no family can drift back to a flat sprite.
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

## Fixed in this pass (2026-12-02, second pass)

- **Vanilla enchantments on MEX weapons.** Sharpness, Smite, Bane of Arthropods, Fire Aspect,
  Knockback and the crit/sweep feedback were cancelled along with the vanilla hit and never
  re-applied, so they did nothing. They now resolve in the single server-side strike; Unbreaking
  and Mending already worked because `ItemStack.damageItem` and `ExperienceOrbEntity` own them.
  Looting is **not** applied by MEX weapon kills yet — the mob's own drop pass reads
  `getLootingModifier` from the damage source, which MEX uses, so vanilla looting applies, but
  MEX does not add any extra multiplier (see "Still open" below).
- **Double damage event.** Armour penetration used to zero `hurtResistantTime` and deal a
  second bypassing hit, which could re-open the victim's invulnerability window. Penetration is
  now one folded damage event.
- **Silent bosses.** Every boss ability fired on a 60-tick timer with no warning. All eleven now
  wind up for 20–48 ticks with a particle ring at the ability's real radius and a sound, and
  announce themselves when they spawn.
- **Dormant altars** could fail silently while consuming the seal, or spawn a boss inside stone.
  They now check config and headroom first, spawn before flipping the altar state, and say why
  they refused.
- **Codex credit** for `weapon_spear` was given for attacking with *any* item, including a
  pickaxe. It now credits the MEX weapon family actually swung.

## Still open (known, not fixed)

- **Looting has no MEX-specific bonus.** Vanilla's own looting applies through the damage
  source; MEX does not add a second stack on top, which is deliberate, but it means a
  Sharpness/Looting weapon behaves like vanilla for drops.
- **Per-link collect flags** (`allowsCollect`) persist and are honoured by the station, but no
  GUI or item action toggles them yet.
- **Boss arena gating**: boss arenas are rooms, not sealed encounters. A boss can be fought from
  the corridor, and there is no lock-in, no wave gate and no post-fight reward chamber.

## Deliberately not fixed this pass

- **The `MEX-jar` Actions artifact cannot be downloaded inside the authoring sandbox** (its
  blob endpoint returns EOF even with a token). This is an environment limit, not a mod defect.
  The build is therefore also published as a real GitHub release, `v0.3.0-rc2`, whose
  `MEX-0.2.0.jar` and `SHA256SUMS.txt` assets are downloadable via
  `gh release download v0.3.0-rc2`; the digest in `docs/TESTING.md` is the same value the CI
  run annotated.
- **Byte-identical JARs are impossible** with ForgeGradle reobfuscation; the content digest is
  the contract and is stable across rebuilds of the same commit.
