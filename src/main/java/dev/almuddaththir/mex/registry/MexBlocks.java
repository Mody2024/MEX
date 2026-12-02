package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.block.AlloyBlock;
import dev.almuddaththir.mex.block.AssemblerBlock;
import dev.almuddaththir.mex.block.DummyBlock;
import dev.almuddaththir.mex.block.FoundryBlock;
import dev.almuddaththir.mex.block.GrinderBlock;
import dev.almuddaththir.mex.block.MexOreBlock;
import dev.almuddaththir.mex.block.ProcessorBlock;
import dev.almuddaththir.mex.block.RuneBlock;
import dev.almuddaththir.mex.block.SalvageBlock;
import dev.almuddaththir.mex.block.TemperingBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraftforge.common.ToolType;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Block + block-item registry: machines, ores, storage blocks. */
public final class MexBlocks {
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(ForgeRegistries.BLOCKS, Mex.MOD_ID);

    public static final RegistryObject<Block> FOUNDRY = machine("foundry", FoundryBlock::new);
    public static final RegistryObject<Block> GRINDER = machine("grinder", GrinderBlock::new);
    public static final RegistryObject<Block> ASSEMBLER = machine("assembler", AssemblerBlock::new);
    public static final RegistryObject<Block> TEMPERING = machine("tempering", TemperingBlock::new);
    public static final RegistryObject<Block> SALVAGE = machine("salvage", SalvageBlock::new);
    public static final RegistryObject<Block> RUNE = machine("rune", RuneBlock::new);
    public static final RegistryObject<Block> ALLOY = machine("alloy", AlloyBlock::new);
    public static final RegistryObject<Block> PROCESSOR = machine("processor", ProcessorBlock::new);
    public static final RegistryObject<Block> DUMMY = machine("dummy", DummyBlock::new);
    public static final RegistryObject<Block> VAULT_STATION = BLOCKS.register("vault_station", dev.almuddaththir.mex.block.VaultStationBlock::new);
    static {
        MexItems.ITEMS.register("vault_station", () -> new BlockItem(VAULT_STATION.get(),
            new Item.Properties().group(ItemGroup.DECORATIONS)));
    }
    public static final RegistryObject<Block> DORMANT_ALTAR = BLOCKS.register("dormant_altar",
        dev.almuddaththir.mex.block.DormantBossAltarBlock::new);
    static {
        MexItems.ITEMS.register("dormant_altar", () -> new BlockItem(DORMANT_ALTAR.get(),
            new Item.Properties().group(ItemGroup.DECORATIONS)));
    }

    public static final RegistryObject<Block> COPPER_ORE = ore("copper_ore", MexItems.RAW_COPPER, 1, 3.0F);
    public static final RegistryObject<Block> TIN_ORE = ore("tin_ore", MexItems.TIN_INGOT, 1, 3.0F);
    public static final RegistryObject<Block> DEEPSLATE_COPPER_ORE =
        ore("deepslate_copper_ore", MexItems.RAW_COPPER, 2, 4.5F);

    public static final RegistryObject<Block> COPPER_BLOCK = storage("copper_block", MexItems.COPPER_INGOT);
    public static final RegistryObject<Block> BRONZE_BLOCK = storage("bronze_block", MexItems.BRONZE_INGOT);
    public static final RegistryObject<Block> STEEL_BLOCK = storage("steel_block", MexItems.STEEL_INGOT);
    public static final RegistryObject<Block> TIN_BLOCK = storage("tin_block", MexItems.TIN_INGOT);

    private static RegistryObject<Block> machine(String name, java.util.function.Supplier<Block> factory) {
        RegistryObject<Block> block = BLOCKS.register(name, factory);
        MexItems.ITEMS.register(name, () -> new BlockItem(block.get(),
            new Item.Properties().group(ItemGroup.DECORATIONS)));
        return block;
    }

    private static RegistryObject<Block> ore(String name,
                                             RegistryObject<Item> drop,
                                             int harvestLevel, float hardness) {
        RegistryObject<Block> block = BLOCKS.register(name,
            () -> new MexOreBlock(drop, harvestLevel, hardness));
        MexItems.ITEMS.register(name, () -> new BlockItem(block.get(),
            new Item.Properties().group(ItemGroup.BUILDING_BLOCKS)));
        return block;
    }

    private static RegistryObject<Block> storage(String name, RegistryObject<Item> material) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new Block(
            AbstractBlock.Properties.create(Material.IRON)
                .hardnessAndResistance(5.0F, 6.0F)
                .sound(SoundType.METAL)
                .setRequiresTool()
                .harvestLevel(1)
                .harvestTool(ToolType.PICKAXE)));
        MexItems.ITEMS.register(name, () -> new BlockItem(block.get(),
            new Item.Properties().group(ItemGroup.BUILDING_BLOCKS)));
        return block;
    }

    private MexBlocks() {
    }
}
