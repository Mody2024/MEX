# MEX — Minecraft Expanded

**Made by Almuddaththir**

MEX is a Forge mod for **Minecraft Java 1.16.5**. The project targets Forge 36.x and Java 8, with a performance-conscious design for older PCs.

## Development status

This repository is the working source project. A feature is not considered complete until it is implemented, built, and tested in a Forge client/server environment. The first engineering milestone establishes the mod bootstrap, material/tier foundation, item registration, resource layout, and CI build.

## Build

- JDK 8
- Gradle wrapper (provided)
- Minecraft Forge 1.16.5 / ForgeGradle 4.1

Run `./gradlew build` (Windows: `gradlew.bat build`). The distributable JAR is created in `build/libs/`.

## Compatibility principles

- Forge capabilities and tags first; optional integrations must not become mandatory dependencies.
- Never assume every modded inventory or ore follows the same implementation.
- Keep server gameplay authoritative and client rendering optional.
- Avoid expensive per-tick scans and unnecessary particles.

## License

License decision pending project-owner confirmation. Do not redistribute this source or binary under an assumed license.