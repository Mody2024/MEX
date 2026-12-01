package dev.almuddaththir.mex.world;

import dev.almuddaththir.mex.registry.MexBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.registry.WorldGenRegistries;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.GenerationStage;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureSpread;
import net.minecraft.world.gen.feature.FeatureSpreadConfig;
import net.minecraft.world.gen.feature.OreFeatureConfig;
import net.minecraft.world.gen.placement.DepthAverageConfig;
import net.minecraft.world.gen.placement.NoPlacementConfig;
import net.minecraft.world.gen.placement.Placement;
import net.minecraftforge.common.world.BiomeGenerationSettingsBuilder;
import net.minecraftforge.event.world.BiomeLoadingEvent;

/**
 * World generation for MEX ore and slag.
 *
 * <p>Purely additive: features are appended to whatever generation list the biome already
 * has, so vanilla terrain, other mods' worldgen and seed stability are preserved.</p>
 */
public final class MexWorldGen {
    public static ConfiguredFeature<?, ?> copperOre;
    public static ConfiguredFeature<?, ?> tinOre;
    public static ConfiguredFeature<?, ?> deepCopperOre;
    public static ConfiguredFeature<?, ?> slagPatches;
    public static final java.util.Map<String, ConfiguredFeature<?, ?>> DUNGEONS = new java.util.LinkedHashMap<>();

    private static ConfiguredFeature<?, ?> ore(BlockState state, int veinSize, int count,
                                               int baseline, int spread) {
        return Feature.ORE
            .withConfiguration(new OreFeatureConfig(OreFeatureConfig.FillerBlockType.BASE_STONE_OVERWORLD,
                state, veinSize))
            .withPlacement(Placement.DEPTH_AVERAGE.configure(new DepthAverageConfig(baseline, spread)))
            .withPlacement(Placement.SQUARE.configure(NoPlacementConfig.INSTANCE))
            .withPlacement(Placement.COUNT.configure(new FeatureSpreadConfig(count)));
    }

    /** Called during common setup so configured features exist before biomes load. */
    public static void bootstrap() {
        copperOre = ore(MexBlocks.COPPER_ORE.get().getDefaultState(), 9, 12, 56, 40);
        tinOre = ore(MexBlocks.TIN_ORE.get().getDefaultState(), 7, 8, 40, 30);
        deepCopperOre = ore(MexBlocks.DEEPSLATE_COPPER_ORE.get().getDefaultState(), 6, 4, 16, 12);
        // No SLAG_BLOCK in this content set; nether slag uses the ore feature instead.
        slagPatches = Feature.ORE
            .withConfiguration(new OreFeatureConfig(OreFeatureConfig.FillerBlockType.NETHERRACK,
                Blocks.MAGMA_BLOCK.getDefaultState(), 8))
            .withPlacement(Placement.RANGE.configure(new net.minecraft.world.gen.placement.TopSolidRangeConfig(10, 0, 110)))
            .withPlacement(Placement.SQUARE.configure(NoPlacementConfig.INSTANCE))
            .withPlacement(Placement.COUNT.configure(new FeatureSpreadConfig(5)));
        for (dev.almuddaththir.mex.world.structure.DungeonTheme theme
                : dev.almuddaththir.mex.world.structure.DungeonTheme.values()) {
            ConfiguredFeature<?, ?> dungeon = new dev.almuddaththir.mex.world.structure.MexDungeonFeature(
                net.minecraft.world.gen.feature.NoFeatureConfig.CODEC, theme)
                .withConfiguration(net.minecraft.world.gen.feature.NoFeatureConfig.INSTANCE)
                .withPlacement(Placement.RANGE.configure(
                    new net.minecraft.world.gen.placement.TopSolidRangeConfig(8, 0, 44)))
                .withPlacement(Placement.SQUARE.configure(NoPlacementConfig.INSTANCE))
                .withPlacement(Placement.COUNT.configure(new FeatureSpreadConfig(1)));
            DUNGEONS.put(theme.getId(), dungeon);
            register("dungeon_" + theme.getId(), dungeon);
        }
        register("copper_ore", copperOre);
        register("tin_ore", tinOre);
        register("deep_copper_ore", deepCopperOre);
        register("slag_patches", slagPatches);
    }

    private static void register(String name, ConfiguredFeature<?, ?> feature) {
        Registry.register(WorldGenRegistries.CONFIGURED_FEATURE,
            new net.minecraft.util.ResourceLocation(dev.almuddaththir.mex.Mex.MOD_ID, name), feature);
    }

    /** Adds MEX features to a biome that is loading, honouring dimension category. */
    public static void decorate(BiomeLoadingEvent event) {
        if (!dev.almuddaththir.mex.MexConfig.COMMON.generateOre.get()) {
            return;
        }
        BiomeGenerationSettingsBuilder generation = event.getGeneration();
        if (generation == null || event.getCategory() == null) {
            return;
        }
        if (event.getCategory() == Biome.Category.THEEND) {
            return;
        }
        if (event.getCategory() == Biome.Category.NETHER) {
            add(generation, slagPatches);
            add(generation, copperOre);
            add(generation, DUNGEONS.get("ashforge"));
            return;
        }
        add(generation, copperOre);
        add(generation, tinOre);
        add(generation, deepCopperOre);
        // One or two themes per biome keeps dungeons rare and biome-appropriate.
        if (dev.almuddaththir.mex.MexConfig.COMMON.generateDungeons.get()) {
            int index = Math.abs(event.getName() == null ? 0 : event.getName().hashCode());
            String[] overworld = { "crypt", "forge", "hive", "rootway", "crystal", "masterwork" };
            add(generation, DUNGEONS.get(overworld[index % overworld.length]));
            add(generation, DUNGEONS.get(overworld[(index / 7) % overworld.length]));
        }
    }

    private static void add(BiomeGenerationSettingsBuilder generation, ConfiguredFeature<?, ?> feature) {
        if (feature != null) {
            generation.getFeatures(GenerationStage.Decoration.UNDERGROUND_ORES).add(() -> feature);
        }
    }

    private MexWorldGen() {
    }
}
