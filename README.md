# MEX — Minecraft Expanded

**Made by Almuddaththir**

MEX is a Forge mod for **Minecraft Java 1.16.5**. The project targets Forge 36.x and Java 8, with a performance-conscious design for older PCs.

## Development status

This repository is the working source project. A feature is not considered complete until it is implemented, built, and tested in a Forge client/server environment. The first engineering milestone establishes the mod bootstrap, material/tier foundation, item registration, resource layout, and CI build.

## Build

- JDK 8
- Gradle 6.8.3 (the CI workflow provisions it)
- Minecraft Forge 1.16.5 / ForgeGradle 4.1

Run `gradle build` after installing Gradle 6.8.3. The CI workflow provisions Gradle automatically. The distributable JAR is created in `build/libs/`.

## Compatibility principles

- Forge capabilities and tags first; optional integrations must not become mandatory dependencies.
- Never assume every modded inventory or ore follows the same implementation.
- Keep server gameplay authoritative and client rendering optional.
- Avoid expensive per-tick scans and unnecessary particles.

## License

License decision pending project-owner confirmation. Do not redistribute this source or binary under an assumed license.
## Current playable-systems work

The first weapon set contains ten material-tier spears. Left-click uses the tiered melee attack; right-click begins charging a thrust, and releasing after the minimum charge attempts a forward-cone hit. Longer charge increases bonus thrust damage. The thrust is resolved on the logical server and uses line-of-sight checks.

This is an early combat implementation, not the final spear system. Dedicated thrust animation/hitbox, Lunge enchantment, balance passes, and in-game client/server testing remain open.

## Build status

GitHub Actions is configured to compile this project on pushes and pull requests. A green CI run is required before calling the source build verified. No release JAR is published until that happens.
