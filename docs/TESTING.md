# Test results

## What has actually been run

The authoritative check is CI (`.github/workflows/build.yml`). The table below records the
result for the current tip, commit `5add409` (run `46979465291`).

| Check | How | Result |
| --- | --- | --- |
| Gradle build (ForgeGradle 5.1, Gradle 7.3.3, JDK 8) | GitHub Actions `build.yml` | ✅ green |
| Reobfuscation / runnable mod JAR | CI verifies `mods.toml`, `Mex.class`, `en_us.json`, `MANIFEST` and `func_` SRG strings inside the JAR | ✅ passed |
| JAR content completeness | CI checks representative models, textures, blockstates, recipes, loot tables, tags and classes inside the JAR | ✅ passed |
| Release artifact + checksum | `MEX-0.2.0.jar`, 741,972 bytes, 233 item models | ✅ `content-sha256=fa79ce1170dd16ce87f6565d0923f2574704177c38ff22dbf776b44f84245dda` |
| Asset integrity | `tools/asset_check.py` in CI | ✅ 233 item models, 18 blockstates, 627 lang keys |
| Recipe item resolution | `tools/gen_recipes.py` now namespaces results; recursive audit of every recipe `item`/`name` value | ✅ no unqualified ids |

The digest above is reported by CI itself (`::notice` annotation and the run summary), so it
can be re-read without downloading the artifact. It is computed over the sorted, unpacked jar
entries because ForgeGradle rewrites zip timestamps after reobfuscation, which makes the plain
file hash differ between identical rebuilds; the file hash is still recorded in `SHA256SUMS.txt`
as a secondary line. A tagged run (`v*`) publishes the JAR and `SHA256SUMS.txt` to a release.

## What has not been run

- Manual in-game play-test on a Forge client.
- Dedicated-server + multiplayer smoke test.
- Automated gameplay/unit tests (no headless harness in the project).
- Load testing with many mods installed.

See `docs/KNOWN_ISSUES.md` for the full list of unverified behaviour.

## Reproducing the checks

```bash
./gradlew clean build
python3 tools/asset_check.py
python3 tools/gen_assets.py      # regenerate procedural textures/models
python3 tools/gen_recipes.py     # regenerate recipes, tags, loot tables
./gradlew runClient              # manual client testing (requires a display)
./gradlew runServer              # manual server testing
```
