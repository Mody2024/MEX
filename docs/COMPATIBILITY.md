# MEX Compatibility

**Minecraft 1.16.5 · Forge 36.2.39 · Java 8**

MEX uses Forge capabilities (`IItemHandler`, `IEnergyStorage`) and Forge item/block tags (`forge:ores/*`, `forge:ingots/*`, `forge:storage_blocks/*`) so modded items, ores, and inventories work without hard dependencies.

## Optional Mod Integrations (`MexCompat`)

- **Iron Chests (`ironchest`) & Storage Drawers (`storagedrawers`):** Vaultlings unload into any nearby `IItemHandler` and route items into inventories that already hold matching items first.
- **Curios (`curios`), Backpacks (`backpack`), Sophisticated Backpacks (`sophisticatedbackpacks`):** Detected safely at startup via `MexCompat.detect()`; never required.
- **Mekanism (`mekanism`) & Thermal (`thermal`):** Detected safely; machines expose standard `IItemHandler` and `IEnergyStorage` capabilities.

All optional integrations fail safe when absent.
