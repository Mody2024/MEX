package dev.almuddaththir.mex.world.structure;

import com.mojang.serialization.Codec;
import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ISeedReader;
import net.minecraft.world.gen.ChunkGenerator;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.NoFeatureConfig;

/** Small, scattered, surface-level ancient monuments; each holds one dormant boss. */
public class MexBossRuinFeature extends Feature<NoFeatureConfig> {
    public MexBossRuinFeature(Codec<NoFeatureConfig> codec) {
        super(codec);
    }

    @Override
    public boolean generate(ISeedReader reader, ChunkGenerator generator, Random random,
            BlockPos origin, NoFeatureConfig config) {
        BlockPos ground = reader.getHeight(net.minecraft.world.gen.Heightmap.Type.WORLD_SURFACE_WG,
            origin.getX(), origin.getZ());
        if (ground.getY() < 62 || ground.getY() > 125) return false;
        BlockPos center = new BlockPos(origin.getX(), ground.getY() - 1, origin.getZ());
        int radius = 4;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                BlockPos p = center.add(x, 0, z);
                if (!reader.getBlockState(p).getMaterial().isSolid()
                        || !reader.getBlockState(p.up()).isAir()
                        || !reader.getFluidState(p.up()).isEmpty()) return false;
            }
        }
        DungeonTheme[] themes = DungeonTheme.values();
        DungeonTheme theme = themes[random.nextInt(themes.length)];
        BlockState floor = theme.floorState();
        BlockState wall = theme.wallState();
        BlockState accent = theme.accentState();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
                BlockPos p = center.add(x, 0, z);
                reader.setBlockState(p, (edge || (Math.abs(x) == radius - 1 && Math.abs(z) == radius - 1))
                    ? wall : floor, 2);
                if (edge && random.nextFloat() < 0.68F) {
                    int h = 1 + random.nextInt(3);
                    for (int y = 1; y <= h; y++) {
                        reader.setBlockState(p.up(y), y == h ? accent : wall, 2);
                    }
                }
            }
        }
        reader.setBlockState(center.up(), net.minecraft.block.Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 2);
        reader.setBlockState(center.up(2), dev.almuddaththir.mex.registry.MexBlocks.DORMANT_ALTAR.get()
            .getDefaultState().with(dev.almuddaththir.mex.block.DormantBossAltarBlock.THEME,
                theme.ordinal()).with(dev.almuddaththir.mex.block.DormantBossAltarBlock.AWAKENED, false), 2);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            reader.setBlockState(center.up().offset(direction, 2), accent, 2);
        }
        return true;
    }
}
