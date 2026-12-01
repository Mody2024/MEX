# Known issues and open items

This file is deliberately blunt. MEX builds into a valid, reobfuscated Forge 1.16.5 JAR, its
asset pipeline and unit tests are green in CI, and every system listed in `docs/FEATURES.md`
is implemented — but the following are real gaps.

## Verification gaps (the big one)

- **No manual client play-test has been recorded.** The build environment has no display and
  no Minecraft installation, so nothing here has been seen running in game. Compilation,
  asset validation, 30 unit tests over the gameplay maths, and static reasoning against the
  1.16.5 sources are the entire verification surface. See `docs/TESTING.md` for the nine
  game-breaking bugs that kind of reasoning found (and fixed) after the code had already
  compiled cleanly — which is exactly why this gap matters.
- **No dedicated-server / multiplayer session has been run.** All gameplay resolution is
  server-authoritative by construction and client code is confined to `client/**`, but that
  has not been exercised with two clients.
- **GUI layout and animation timing are unverified.** Machine screens draw procedurally, so
  overlapping elements would only be visible in game. The 7-slot Assembly Station layout puts
  its last slot at x=164 of a 208-wide panel, which is inside the panel but close to the edge.
- **Balance numbers are first-pass.** Weapon damage curves (attack speed 0.5–2.3 versus
  vanilla's 4.0), boss health 220–420, spawn weights and machine fuel economy (coal = 200
  ticks) have never been measured in play.

## Known limitations by system

- **Dungeons are single buried rooms** with a chest, a themed spawner and a boss chance. They
  are real structures with their own palettes and loot tables, but there are no corridors,
  multiple rooms or floors yet, and no in-world explorer's map pointing at them.
- **The Vaultling has capacity upgrades but no speed/range/collection upgrades.** Pod levels
  raise slots and per-slot capacity, filters and protected items work, and unloading targets
  any `IItemHandler` — but collection radius, follow speed and trip scheduling are fixed.
- **Creatures are stylised rather than bespoke art.** Nine body shapes (humanoid, quad, blob,
  wraith, brute, maw, manta, tall, beast) are real model hierarchies with their own pivots and
  per-creature details (horns, back spikes, held weapons, plate), each archetype has its own
  64×64 texture, and animation covers idle/walk/attack/hurt/stagger/death — but creatures
  sharing a body shape share a silhouette. There are no bespoke one-off models per creature.
- **Creature glow uses a second full-bright pass**, which is cheap but doubles the vertex
  count for the glowing parts of bosses.
- **Legendary abilities use vanilla effects and radius queries.** Chain lightning and quake
  are functional but visually plain (no custom particle arcs).
- **Sounds are vanilla sound events.** MEX ships no custom audio assets, so there is no
  `sounds.json` content beyond the vanilla references already present.
- **Thrown weapons (boomerang, javelin, throwing knife) resolve through the family profile**
  rather than a bespoke projectile with a visible flight arc and a returning animation.
- **AETHER is a reserved material tier**: it has stats, a Codex entry and salvage rules, but
  no ore, ingot, recipes or weapon line, so it is unreachable in survival.
- **Forge Energy is receive-only.** Machines accept FE/RF through `IEnergyStorage` and never
  push power back out, and there is no FE-powered variant of the Assembly Station (which is
  fuel-free by design).
- **Curios, Iron Chests, Storage Drawers and backpacks are probed but not integrated.**
  `MexCompat` detects them and MEX storage works with anything exposing `IItemHandler`, but
  there is no Curios slot, no Iron Chests upgrade path and no drawer interaction.

## Fixed in this release (previously listed here)

- Machine GUIs crashing the client, the melee strike recursion, per-tick fuel burn, the inert
  Tempering/Rune/Salvage machines, zero stack limits on empty slots, the empty Assembly
  Station GUI, saturated armour penetration and tooltip-only quality are all fixed — see
  `docs/TESTING.md` and `CHANGELOG.md`.

## Balance notes

- Attack speed is expressed as an absolute value (0.5–2.3) rather than vanilla's 4.0 baseline,
  so every MEX weapon swings slower than a vanilla sword and compensates with reach, cone
  hits, charged thrusts, stagger and penetration. This is intentional but untuned.
- Machine heat bands assume a player tends the machine; an unattended hot machine will drift
  into the overheated band and produce slag.
