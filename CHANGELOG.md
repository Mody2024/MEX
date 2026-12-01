# Changelog

## Unreleased
- Build: add Gradle wrapper (7.3.3), finalize `jar` with `reobfJar` so the JAR runs outside the dev environment.
- CI: use wrapper, validate wrapper, verify JAR contents/reobfuscation, upload JAR artifact, build `mex/**` branches.
- Fix: wood/flint/stone spear tiers had empty repair ingredients; repair suppliers are now lazily cached.
- Docs: README toolchain notes corrected (ForgeGradle 5.1).
