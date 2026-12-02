# Known issues and open items

This file is deliberately blunt. MEX compiles into a valid Forge 1.16.5 JAR and every
system listed in `docs/FEATURES.md` is implemented, but the following are real gaps.

## Verification gaps

- **See `docs/AUDIT_2026-12-02.md`** for the repair log of this pass: what was broken, the
  root cause, and what is still open.

- **No manual client play-test has been recorded.** Everything has been verified by
  compilation, static content checks (`tools/asset_check.py`) and code review. Balance,
  feel, GUI layout and animation timing are untested by a human in-game.
- **No dedicated-server smoke test has been run** in a real server process. All gameplay
  logic is server-authoritative by construction and client code is confined to
  `client/**`, but an actual two-player test is still outstanding.
- **No automated gameplay tests.** There is no headless world harness, so entity ticking,
  machine processing and quest completion are validated by inspection only.

## Known limitations by system

- **Creature rendering** uses one shared procedural low-poly model with shape/size/colour
  variations and archetype-specific silhouette details rather than 40 unique baked models or
  hand-authored textured rigs. Each of the 40 archetypes now receives its own generated 64x64
  palette/pattern texture, but the textures are procedural rather than hand-painted. The model
  geometry remains shared cuboid-based art.
- **Creature animations** now include procedural gait parts for humanoid, brute, tall,
  quadruped/beast, manta, wraith, blob and maw body families, plus bob/lean/stagger motion.
  These are lightweight cuboid animations, not skeletal rigs or bespoke animation sets.
- **Legendary abilities** use vanilla effects and simple radius queries. Chain lightning
  and quake are functional but visually plain (no custom particle arcs yet).
- **Boomerang / javelin / throwing knife** return behaviour is handled by the family profile
  and projectile damage, not a bespoke flight arc renderer.
- **Dungeons** now generate a central vault with two or three connected side chambers and
  short corridors, plus a themed chest and spawner. They are single-level structures; multi-floor
  layouts, an in-world structure map, and manual world-generation validation remain outstanding.
- **Structure map markers**: the Codex shows discovered places, but there is no in-world
  explorer's map item showing dungeon markers yet.
- **Machine upgrades**: five modules exist (speed, heat, precision, efficiency, output),
  but there is no multi-module slot rack — a machine holds exactly one module.
- **Vaultling unload-at-home** uses a home position bound on first deploy; automated
  round-trip scheduling is coarse (no per-chest deposit routing UI yet).
- **Sounds** are vanilla sound events; MEX ships no custom audio assets.

## Balance notes

- Boss difficulty numbers (health 220–420, damage 13–20) are initial values and expect
  tuning after real fights.
- Spawn weights were chosen to keep vanilla spawn balance intact; they may need adjustment
  once measured in a populated world.
