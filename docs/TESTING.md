# MEX testing and verification record

This file separates what was **executed and observed** from what was only **compiled or
inspected**. Nothing here is a claim of gameplay QA that has not actually happened.

Current verified build: tag `v0.3.0-rc2`, commit `2425cb7`, on branch `arena/da9fbe7f-mex`
(PR #31). The tag is a real GitHub release with the JAR attached, so the artifact described
below can be downloaded without access to Actions artifacts.

| Field | Value |
| --- | --- |
| Workflow run | `47160979431` (tag push) — **success** |
| Build time | ~2 min including Gradle/MCP setup |
| Artifact | `MEX-0.2.0.jar` |
| Size | `1,057,735 bytes` |
| Item models | 235 |
| Entity skins | 42 |
| Sound events | 6 (`vaultling.ambient`, `.hurt`, `.death`, `.reject`, `.deposit`, `.link`) |
| Lang keys | 734 |
| Content SHA-256 | `8fd93cac681b8b0a473389bd47a53988937517862d3d00bb95f632f839ddca3f` |
| Release page | `gh release view v0.3.0-rc2` — assets `MEX-0.2.0.jar`, `SHA256SUMS.txt` |

The JAR is not byte-reproducible (ForgeGradle reobfuscation rewrites zip entry timestamps and
ordering after each build — proven by run `46977603968`). The **content digest** is the
verification contract instead: CI unpacks the JAR, hashes every file in sorted order, hashes
that manifest, and publishes the result. That value is stable across rebuilds of the same
commit.

## 1. Checks that actually run in CI, and pass

These are executed by `.github/workflows/build.yml` on every push. All are green on
`47160979431` (and on every commit since).

### 1.1 Asset validation — `python3 tools/asset_check.py`

Passed with the counts in the table above. It fails the build when:

- an item or block model references a texture that does not exist;
- a blockstate references a missing model;
- a lang `item.mex.*` key has no model;
- **an archetype (creature or boss) has no entity skin** — added this round, because every
  archetype used to point at a non-existent texture and rendered as the missing-texture
  checkerboard;
- a renderer fallback skin is missing;
- a `sounds.json` event has no file, no subtitle, or no lang key; a sound file is not
  referenced by any event;
- a dungeon theme's chest table (base or `_elite`) does not exist;
- a recipe references an item with no model, or an item model is unreachable (no recipe,
  assembly-station weapon, spawn egg, block item, machine output, loot source or legendary);
- **a lang key used in Java is missing**, including the dynamic Codex keys built from a dungeon
  theme, weapon family or material id (verified by deleting one and watching the check fail).

### 1.2 Gameplay logic checks — `tools/logic_check`, `javac` + `java`

This is a plain-JDK harness that compiles the **real production sources** for `MexMaterial`,
`WeaponFamily`, `WeaponStats`, `CombatMath`, `OverhaulRules`, `MachineHeat`, `BossArchetypes`,
`BossTelegraph` and `VaultMath` (no Minecraft imports in those files) and then executes
assertions. It is a unit test, not a game test. Every assertion calls the production method the
game calls; none restates a hardcoded expected table.

Passing assertion groups on `47160979431`:

- 11 materials: damage progression order, gold's damage-for-speed trade-off, positive
  durability/speed factors, id round-trip.
- 143 family × material stat blocks: positive damage, plausible final attack speed
  (4 + modifier in `[1.0, 9.0]`), reach, durability, armour pen `[0, 0.95]`, crit `[0, 0.6]`,
  cooldown `[3, 45]` ticks, stamina `<= 1.5`.
- Family ordering for every material: a halberd never out-reaches, out-damages, out-swings or
  out-stamina-economises a dagger.
- Heat model: all five bands at their exact thresholds, clamping at 0 and max, quality deltas
  (optimal positive, overheated negative), scrap chance zero at optimal and positive when
  overheated, cold machines make no progress, every band has a `machine.mex.heat.*` key.
- Vanilla enchantment damage (`CombatMath.enchantmentDamageBonus`): Sharpness I = +1.0 and V =
  +3.0, Smite/Bane V = +12.5 but only against the right creature attribute, no bonus without
  enchantments, and Fire Aspect II = 8 s while level 0 burns for nothing.
- Combat padding: Momentum scales with real speed and charge and stays under +2 at level II,
  Counter decays across its three-second window and expires, Tidal is water > rain > dry.
- Elytra: a hover is not a dive, a dive is, the multiplier never exceeds 1.9×, the flat bonus
  never exceeds 7, Skydive levels add value, a steeper dive beats a shallow one, and the dive
  cooldown is at least 20 ticks.
- Caps: sprint bonus is capped, reach never exceeds 6.5, armour penetration stays under 85 %,
  charge ticks map to 0..1, and the tap cooldown stays in 4..20 ticks. Every family × material
  cooldown lands in 4..60 ticks.
- Re-forge: only upward tiers count, a tier is not its own upgrade, gold and aether are outside
  the order, the level advances by exactly one and clamps at 3, and the level gate refuses a
  maxed weapon.
- Bosses: all eleven bosses are present, each has at least three phases, every phase has a
  telegraph with a wind-up of at least 15 ticks, a cooldown longer than its wind-up and a
  warning particle, and an unknown boss or overrun phase falls back instead of going silent.
- Vault capacity: 9/18/27/36 slots by pod level, capacity grows monotonically, hostile save
  values clamp, and loading an oversized old save never shrinks the vault.

**Bugs this harness caught (and that were then fixed):**

1. `WeaponStats` multiplied the family attack-speed modifier by the material speed factor,
   which made steel and gold halberds *faster than daggers* while also out-damaging them.
2. `MachineHeat.setMaxHeat` clamps to a 200 minimum, which my first test scale violated — the
   harness proved the clamp, then the test was corrected to the real scale.
3. `OverhaulRules.nextLevel` returned 4 for a weapon already at the cap of 3 (the assertion
   "advances by exactly one and clamps" failed and the method was fixed, not the test).
4. Gold was initially inside the overhaul order, so a re-forge could move a steel weapon onto a
   faster-but-fragile side-grade and call it an upgrade. The order was corrected.

### 1.3 Build, reobfuscation check, digest

`./gradlew clean build` (Java 8) succeeds, the JAR is confirmed reobfuscated, and the content
digest/size/model count are published as a run annotation and in `SHA256SUMS.txt`.

## 2. Work that was verified by inspection or by generated output (not executed)

- **Weapon held-out models**: all 130 weapons (13 families × 10 materials) now carry a
  four-part model generated by `tools/generate_weapon_models.py`. Verified by `asset_check`
  (texture references resolve, every entry has an element list), by re-running the generator
  for determinism, and by rendering the thirteen silhouettes off the model JSON into a contact
  image, which showed thirteen distinct shapes. **Not** verified: how they look in a real hand,
  whether the grip sits naturally in first person, or UV alignment against the art.
- **Creature models and animation** (`CreatureModel`): nine body-family rigs with jointed
  heads, jaws, arms, legs, wings, tails, spines, capes and halos; animation is state-driven
  (gait, head tracking, jaw, attack swing, hurt recoil, hover, death collapse). Verified by
  reading the transform math (absolute model space, ground normalisation at y = 24) and by
  compiling. **Not** verified: in-game silhouettes, joint ranges, whether any part clips.
- **Entity skins**: 41 hand-built 64×64 skins plus a neutral fallback. Verified by rendering a
  contact sheet and inspecting it, and by `asset_check`. **Not** verified: how they read under
  in-game lighting and at distance.
- **Dungeon layout**: three-stage antechamber → great hall (two wings) → boss arena, with
  carved doorways, arches, pillars, lighting, tiered chests and spawners. Verified by code
  review and compilation. **Not** verified: that a world actually generates one, that the
  corridors line up in every orientation, or that the footprint validation passes often
  enough to be visible in play.
- **Vaultling storage**: single-owner `IInventory` view, `IItemHandler` capability, per-slot
  filters, protected items, per-slot capacity, single drop path, Deposit Now / Collect Now,
  Sort, per-link routing filters and Lootr refusal. Verified by reading the paths end to end, by
  compiling, and (for the capacity curve and the save-load rule) by executed assertions; the
  sort routine was reasoned through case by case. **Not** verified by a play test, and the
  panel's pixel geometry has still never been rendered.
- **Sounds**: six synthesised WAVs, declared with subtitles, validated by `asset_check`.
  Verified as valid audio files and correct JSON. **Not** verified: that they sound good.
- **Loot tables**: three pools per theme plus an `_elite` variant, all item ids checked against
  real models. Verified as data. **Not** verified by opening a chest in game.

## 3. What has *not* been tested at all

- **No client play-test.** No human or automated session has launched the game, opened a GUI,
  fought a boss or watched an animation.
- **No dedicated-server run.** All gameplay code is server-authoritative and client code is
  confined to `client/**`, but no two-player or headless-server session was executed.
- **No world-generation soak test.** Dungeon generation has never been observed in a real
  world; spawn rates, overlap with caves and performance impact are unmeasured.
- **No save/load or upgrade-path test.** Existing worlds from earlier commits were not loaded;
  NBT additions are additive and the Vaultling loader tolerates old data by inspection only.
- **No balance data.** Weapon numbers, boss health/damage and spawn weights are design values,
  not measurements.
- **No mod-compatibility matrix run.** Lootr, JEI, Curios and similar were not installed
  alongside the build.

## 4. How to reproduce these results

```bash
# static + gameplay logic + build (what CI does)
python3 tools/asset_check.py
mkdir -p build/logic-check
javac -d build/logic-check \
  src/main/java/dev/almuddaththir/mex/material/MexMaterial.java \
  src/main/java/dev/almuddaththir/mex/weapon/WeaponFamily.java \
  src/main/java/dev/almuddaththir/mex/weapon/WeaponStats.java \
  src/main/java/dev/almuddaththir/mex/weapon/CombatMath.java \
  src/main/java/dev/almuddaththir/mex/weapon/OverhaulRules.java \
  src/main/java/dev/almuddaththir/mex/entity/BossArchetypes.java \
  src/main/java/dev/almuddaththir/mex/entity/BossTelegraph.java \
  src/main/java/dev/almuddaththir/mex/entity/VaultMath.java \
  src/main/java/dev/almuddaththir/mex/machine/MachineHeat.java \
  tools/logic_check/dev/almuddaththir/mex/logic/LogicChecks.java
java -cp build/logic-check dev.almuddaththir.mex.logic.LogicChecks
./gradlew clean build
```

The logic checks need no Minecraft runtime and no network access.

## 5. What ships, and how to check it yourself

| Field | Value at `v0.3.0-rc2` (`2425cb7`) |
| --- | --- |
| JAR | `MEX-0.2.0.jar` (`build/libs/`, release asset), 1,057,735 bytes |
| Content SHA-256 | `8fd93cac681b8b0a473389bd47a53988937517862d3d00bb95f632f839ddca3f` |
| Release page | `gh release view v0.3.0-rc2` — assets `MEX-0.2.0.jar`, `SHA256SUMS.txt` |
| Forge / MC | 1.16.5 · Forge 36.2.39 · Java 8 · MCP `20210309-1.16.5` |
| CI artifacts | `MEX-jar` (the jar), `MEX-checksum` (`SHA256SUMS.txt`) |
| Release | `v0.3.0-rc2` (this build) and `v0.2.0` (previous). Tags are immutable; later docs-only commits do not change the JAR |

To verify a downloaded jar against this table (the release asset, or the `MEX-jar` artifact):

```bash
tmp=$(mktemp -d) && unzip -q MEX-0.2.0.jar -d "$tmp"
(cd "$tmp" && find . -type f -print0 | sort -z | xargs -0 sha256sum) \
  | sed 's| \./| |' > "$tmp/manifest"
sha256sum "$tmp/manifest"
```

The second line is the content digest: it must equal the value above for the same commit.
The release asset is the practical download route: build artifacts (`MEX-jar`) live behind a
blob endpoint the authoring sandbox could not reach, but the release upload is a normal
release asset served from `github.com`/`release-assets.githubusercontent.com` and can be
fetched with `gh release download v0.3.0-rc2 --pattern MEX-0.2.0.jar`.
The plain `sha256sum MEX-0.2.0.jar` will **not** match between builds, and that is expected
(see the note at the top of this file).

## 6. Honest summary

- **Executed and passing:** asset validation, weapon/heat logic assertions, full Forge 1.16.5
  build, reobfuscation check, content digest.
- **Compiled and reviewed, not executed:** everything that needs a running game (models,
  animation, dungeons, Vaultling UI, sounds, loot in chests, boss fights in a real world).
- **Attempted and impossible in this environment:** launching a Minecraft 1.16.5 client or
  server. There is no Minecraft installation, and the sandbox's outbound access is limited to
  `github.com`, `codeload.github.com`, `api.github.com`, `registry.npmjs.org`, `pypi.org` and
  `files.pythonhosted.org`; Mojang's asset/version endpoints (`piston-meta.mojang.com`,
  `libraries.minecraft.net`, `resources.download.minecraft.net`) and Forge's Maven are not
  reachable, so no game jar, assets or Forge userdev can be fetched. A launcher therefore
  cannot be assembled here, and no launch was attempted rather than simulated.
- **Not attempted:** client play-test, dedicated-server test, worldgen soak, balance tuning.
