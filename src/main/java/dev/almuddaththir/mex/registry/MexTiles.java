package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.machine.TileAlloy;
import dev.almuddaththir.mex.machine.TileAssembler;
import dev.almuddaththir.mex.machine.TileDummy;
import dev.almuddaththir.mex.machine.TileFoundry;
import dev.almuddaththir.mex.machine.TileGrinder;
import dev.almuddaththir.mex.machine.TileProcessor;
import dev.almuddaththir.mex.machine.TileRune;
import dev.almuddaththir.mex.machine.TileSalvage;
import dev.almuddaththir.mex.machine.TileTempering;
import net.minecraft.tileentity.TileEntityType;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Tile entity type registry for every MEX machine. */
public final class MexTiles {
    public static final DeferredRegister<TileEntityType<?>> TILES =
        DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, Mex.MOD_ID);

    public static final RegistryObject<TileEntityType<TileFoundry>> FOUNDRY =
        TILES.register("foundry", () -> TileEntityType.Builder
            .create(TileFoundry::new, MexBlocks.FOUNDRY.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileGrinder>> GRINDER =
        TILES.register("grinder", () -> TileEntityType.Builder
            .create(TileGrinder::new, MexBlocks.GRINDER.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileAssembler>> ASSEMBLER =
        TILES.register("assembler", () -> TileEntityType.Builder
            .create(TileAssembler::new, MexBlocks.ASSEMBLER.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileTempering>> TEMPERING =
        TILES.register("tempering", () -> TileEntityType.Builder
            .create(TileTempering::new, MexBlocks.TEMPERING.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileSalvage>> SALVAGE =
        TILES.register("salvage", () -> TileEntityType.Builder
            .create(TileSalvage::new, MexBlocks.SALVAGE.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileRune>> RUNE =
        TILES.register("rune", () -> TileEntityType.Builder
            .create(TileRune::new, MexBlocks.RUNE.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileAlloy>> ALLOY =
        TILES.register("alloy", () -> TileEntityType.Builder
            .create(TileAlloy::new, MexBlocks.ALLOY.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileProcessor>> PROCESSOR =
        TILES.register("processor", () -> TileEntityType.Builder
            .create(TileProcessor::new, MexBlocks.PROCESSOR.get())
            .build(null));

    public static final RegistryObject<TileEntityType<TileDummy>> DUMMY =
        TILES.register("dummy", () -> TileEntityType.Builder
            .create(TileDummy::new, MexBlocks.DUMMY.get())
            .build(null));

    public static final RegistryObject<TileEntityType<dev.almuddaththir.mex.machine.TileVaultStation>> VAULT_STATION =
        TILES.register("vault_station", () -> TileEntityType.Builder
            .create(dev.almuddaththir.mex.machine.TileVaultStation::new, MexBlocks.VAULT_STATION.get())
            .build(null));

    private MexTiles() {
    }
}
