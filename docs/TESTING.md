# Test results

## What has actually been run

The Forge registry-startup fix explicitly initializes `MexCreatures` in the mod constructor before deferred registries are attached to the mod event bus. The matching build is required to validate this latest source revision.

| Check | How | Result |
| --- | --- | --- |
| Gradle build (ForgeGradle 5.1, Gradle 7.3.3, JDK 8) | GitHub Actions `build.yml` | ✅ green |
| Reobfuscation / runnable mod JAR | CI verifies `mods.toml`, `Mex.class`, `en_us.json`, `MANIFEST` and `func_` SRG strings inside the JAR | ✅ passed |
| JAR artifact upload | `actions/upload-artifact` | ✅ artifact `MEX-jar` |
| Asset integrity | `tools/asset_check.py` in CI | ✅ 224 item models, 16 blockstates, 589 lang keys, 0 missing textures/models |
| Recipe/tag item resolution | custom script over `data/mex/recipes/**` | ✅ every `mex:` reference resolves to a registered item |
| Source compile surface | 102 Java files, ~9.3k lines | ✅ compiles |

The CI job is the authoritative build check; each green run corresponds to a commit on
this branch. Compile regressions are surfaced as `build-failure` issues with the exact
`error:` output, which is how every fix in the commit history was diagnosed.

## What has not been run

- Manual in-game play-test on a Forge client.
- Dedicated-server + multiplayer smoke test.
- Automated gameplay/unit tests (no headless harness in the project).
- Load testing with many mods installed.

These are tracked in `docs/KNOWN_ISSUES.md` rather than claimed as verified.

## Reproducing the checks

```bash
./gradlew clean build
python3 tools/asset_check.py
python3 tools/gen_assets.py      # regenerate procedural textures/models
python3 tools/gen_recipes.py     # regenerate recipes, tags, loot tables
./gradlew runClient              # manual client testing (requires a display)
./gradlew runServer              # manual server testing
```
