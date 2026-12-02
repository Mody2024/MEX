# Compatibility policy

MEX targets Forge 1.16.5. Integration is capability- and tag-based where possible.

- Items and materials: use Forge tags such as `forge:ingots/copper`, `forge:ingots/bronze`, and `forge:ingots/steel`.
- Inventories: integrate through Forge `IItemHandler` capabilities; unsupported inventories must fail safely.
- Curios, energy APIs, and specific storage mods remain optional integrations and must be guarded by mod-presence checks.
- No compatibility claim is universal until tested against the named mod version.
- World generation must use additive features and must not replace another mod's registered content.
