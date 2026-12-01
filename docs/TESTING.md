# Test results

Everything in this file was actually executed. Where a check could not be run, it is listed
under "What has not been run" instead of being implied.

## What has actually been run

| Check | How | Result |
| --- | --- | --- |
| Gradle build (ForgeGradle 5.1, Gradle 7.3.3, JDK 8) | GitHub Actions `build.yml` (`clean build -x test`) | ✅ green |
| Unit tests | `./gradlew test` (JUnit 4) — 5 suites, 30 tests | ✅ green |
| Zero-test guard | `tools/test_report.py` parses the JUnit XML and fails if 0 tests ran | ✅ 30 tests, 0 failures |
| Reobfuscation / runnable mod JAR | CI verifies `mods.toml`, `Mex.class`, `en_us.json`, `MANIFEST` and `func_` SRG strings inside the JAR | ✅ passed |
| JAR content completeness | CI asserts 3D weapon base models with `elements`/`rotation`, per-material part textures, ≥9 lit machine models, ≥40 entity textures, machine blockstates, recipes, loot tables, Forge tags and key classes are inside the JAR | ✅ passed |
| Asset integrity | `tools/asset_check.py` in CI **and locally** | ✅ 411 JSON files, 268 item models, 25 block models, 16 blockstates, 625 lang keys, 1430 checks |
| Generator determinism | CI regenerates weapon models, machine models and entity textures and fails on any diff against the committed assets | ✅ byte-identical |
| 3D model previews | `tools/preview_models.py` renders the models to images for art QA | ✅ rendered |
| Recipe/tag item resolution | `tools/asset_check.py` over `data/mex/recipes/**` and `data/forge/tags/**` | ✅ every `mex:` reference resolves to a registered, modelled item |

### What the unit tests cover

The gameplay maths is pure logic, so it is tested directly rather than by inspection:

- `WeaponStatsTest` — the whole 13 × 11 weapon matrix produces sane stats; damage rises with
  material tier; armour penetration is not saturated (regression guard for the old additive
  formula); part quality scales damage and durability; the vanilla attack-speed convention
  holds; within one family a faster material always shortens the cooldown.
- `WeaponFamilyTest` — 13 families, unique ids, positive combat numbers, correct
  polearm/two-handed/thrown groupings, safe lookup fallbacks.
- `MexMaterialTest` — 11 materials, ordering of damage and durability, safe lookup fallbacks.
- `MachineHeatTest` — band thresholds, heat clamping, cooling floor, the optimal-beats-
  overheated quality rule, scrap chance, and that every band has a translation key.
- `WeaponMasteryTest` — the level curve is monotonic and capped, and the damage / cooldown /
  exhaustion bonuses grow with rank while staying bounded.

### Bugs this audit found by reading the code against the 1.16.5 sources

These compiled cleanly and would only have shown up in game, which is why they are listed
here: they were found by static reasoning against the actual Minecraft/Forge API, not by a
play-test.

1. **Every machine GUI would have crashed the client.** Machine containers tracked no int
   array on the client, so the first `SWindowProperty` packet indexed an empty list in
   `Container#updateProgressBar`. Containers now track an array on both sides and resolve
   the real client tile from the `BlockPos` Forge writes into the `openGui` payload.
2. **The first weapon hit would have overflowed the stack.** MEX damage re-fires
   `LivingAttackEvent` with the same player as source; the handler resolved that nested event
   too. A re-entrancy guard in `WeaponUtil` now lets those events through untouched.
3. **Six machines burned one fuel item per tick** (a stack of coal lasted three seconds).
4. **The Tempering Furnace deleted the player's weapon** (its recipe input was
   `ItemStack.EMPTY`, so it never matched, and its empty output consumed the input).
5. **The Rune Engraver had no recipes at all** and the Salvage Station only accepted three
   vanilla swords.
6. **An empty machine slot reported a stack limit of 0**, so hoppers and pipes could never
   insert into a MEX machine.
7. **The Assembly Station GUI rendered nothing** (it read a tile entity the client never had).
8. **Armour penetration was a dead stat** — nearly every weapon sat on the 0.95 cap.
9. **Assembled/tempered quality only changed the tooltip**, not how the weapon fought.
10. **The Combat Testing Dummy measured nothing.** Its only hook absorbed damage dealt *to a
    player* standing near a dummy (a PvP shield), while striking the block itself did nothing
    and right-clicking it reported "this machine is broken".

## What has not been run

- **Manual in-game play-test on a real Forge client.** No display or Minecraft installation
  is available in the build environment, so GUI layout, animation timing, balance and feel
  are unverified by a human.
- **Dedicated-server + two-client multiplayer test.** All gameplay resolution is
  server-authoritative by construction and client code is confined to `client/**`, but no
  real session has been run.
- **Compatibility testing against other mods.** Integration points are capability- and
  tag-based (see `docs/COMPATIBILITY.md`) but no modpack combination has been loaded.
- **Performance measurement on real hardware.** Particle counts are config-scaled and
  rendering avoids per-mob baking, but no frame-time data has been collected.

These are tracked in `docs/KNOWN_ISSUES.md` rather than claimed as verified.

## Reproducing the checks

```bash
./gradlew clean build          # compiles, reobfuscates and runs the unit tests
./gradlew test                 # unit tests only
python3 tools/test_report.py   # summarises build/test-results/test, fails on 0 tests
python3 tools/asset_check.py   # models, textures, lang keys, recipes, tags
python3 tools/preview_models.py  # renders 3D model previews for art QA
python3 tools/gen_weapon_models.py && python3 tools/gen_machine_models.py \
  && python3 tools/gen_entity_textures.py   # regenerate assets (must produce no diff)
./gradlew runClient            # manual client testing (requires a display)
./gradlew runServer            # manual server testing
```
