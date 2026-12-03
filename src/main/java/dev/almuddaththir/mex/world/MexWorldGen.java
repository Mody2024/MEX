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
import net.minecraft.world.gen.feature.FeatureSpreadConfig;
import net.minecraft.world.gen.feature.OreFeatureConfig;
import net.minecraft.world.gen.placement.DepthAverageConfig;
import net.minecraft.world.gen.placement.NoPlacementConfig;
import net.minecraft.world.gen.placement.Placement;
import net.minecraftforge.common.world.BiomeGenerationSettingsBuilder;
import net.minecraftforge.event.world.BiomeLoadingEvent;

/**
 * Additive MEX ore, slag and dungeon world generation.
 *
 * <p>Ore and dungeon configuration switches are independent: disabling ore generation
 * must never accidentally disable dungeon generation.</p>
 */
public final class MexWorldGen {
    public static ConfiguredFeature<?, ?> copperOre;
    public static ConfiguredFeature<?, ?> tinOre;
    public static ConfiguredFeature<?, ?> deepCopperOre;
    public static ConfiguredFeature<?, ?> slagPatches;
    public static ConfiguredFeature<?, ?> bossRuins;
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
        slagPatches = Feature.ORE
            .withConfiguration(new OreFeatureConfig(OreFeatureConfig.FillerBlockType.NETHERRACK,
                Blocks.MAGMA_BLOCK.getDefaultState(), 8))
            .withPlacement(Placement.RANGE.configure(new net.minecraft.world.gen.placement.TopSolidRangeConfig(10, 0, 110)))
            .withPlacement(Placement.SQUARE.configure(NoPlacementConfig.INSTANCE))
            .withPlacement(Placement.COUNT.configure(new FeatureSpreadConfig(5)));
        bossRuins = new dev.almuddaththir.mex.world.structure.MexBossRuinFeature(
            net.minecraft.world.gen.feature.NoFeatureConfig.CODEC)
            .withConfiguration(net.minecraft.world.gen.feature.NoFeatureConfig.INSTANCE)
            .withPlacement(Placement.TOP_SOLID_HEIGHTMAP.configure(NoPlacementConfig.INSTANCE))
            .withPlacement(Placement.SQUARE.configure(NoPlacementConfig.INSTANCE))
            .withPlacement(Placement.CHANCE.configure(new net.minecraft.world.gen.placement.ChanceConfig(180)));
        register("dormant_boss_ruins", bossRuins);
        for (dev.almuddaththir.mex.world.structure.DungeonTheme theme
                : dev.almuddaththir.mex.world.structure.DungeonTheme.values()) {
            // Dungeons are rooms inside rock, so they use the depth-average placement rather
            // than "on top of the height map" — the latter put them on the surface, where the
            // ceiling (and therefore the Codex discovery signal) made no sense.
            ConfiguredFeature<?, ?> dungeon = new dev.almuddaththir.mex.world.structure.MexDungeonFeature(
                net.minecraft.world.gen.feature.NoFeatureConfig.CODEC, theme)
                .withConfiguration(net.minecraft.world.gen.feature.NoFeatureConfig.INSTANCE)
                .withPlacement(Placement.DEPTH_AVERAGE.configure(
                    new net.minecraft.world.gen.placement.DepthAverageConfig(12, 20)))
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

    /** Adds MEX features to a biome that is loading, honouring independent config switches. */
    public static void decorate(BiomeLoadingEvent event) {
        BiomeGenerationSettingsBuilder generation = event.getGeneration();
        if (generation == null || event.getCategory() == null) {
            return;
        }

        boolean generateOres = dev.almuddaththir.mex.MexConfig.COMMON.generateOre.get();
        boolean generateDungeons = dev.almuddaththir.mex.MexConfig.COMMON.generateDungeons.get();

        if (event.getCategory() == Biome.Category.THEEND) {
            // The rift dungeon is the only way to reach rift_monarch, so it has to exist in
            // the End; unrelated overworld features stay out.
            if (generateDungeons) {
                add(generation, DUNGEONS.get("rift"));
            }
            return;
        }
        if (event.getCategory() == Biome.Category.NETHER) {
            if (generateOres) {
                add(generation, slagPatches);
                add(generation, copperOre);
            }
            if (generateDungeons) {
                add(generation, DUNGEONS.get("ashforge"));
                add(generation, DUNGEONS.get("hive"));
            }
            return;
        }

        if (dev.almuddaththir.mex.MexConfig.COMMON.generateBossRuins.get()
                && dev.almuddaththir.mex.MexConfig.COMMON.bossesEnabled.get()) {
            addSurface(generation, bossRuins);
        }
        if (generateOres) {
            add(generation, copperOre);
            add(generation, tinOre);
            add(generation, deepCopperOre);
        }
        if (generateDungeons) {
            // Ocean biomes get the drowned ruin so drowned_sovereign and its themed ruin
            // are reachable; every other overworld biome draws from the land themes.
            String theme = "crypt";
            if (event.getCategory() == Biome.Category.OCEAN
                    || event.getCategory() == Biome.Category.BEACH) {
                theme = "drowned";
            } else {
                String[] overworld = { "crypt", "forge", "rootway", "crystal", "masterwork",
                    "rift_cavern", "astral" };
                int index = Math.floorMod(event.getName() == null ? 0 : event.getName().hashCode(),
                    overworld.length);
                theme = overworld[index];
            }
            add(generation, DUNGEONS.get(theme));
        }
    }

    private static void addSurface(BiomeGenerationSettingsBuilder generation, ConfiguredFeature<?, ?> feature) {
        if (feature != null) {
            generation.getFeatures(GenerationStage.Decoration.SURFACE_STRUCTURES).add(() -> feature);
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
