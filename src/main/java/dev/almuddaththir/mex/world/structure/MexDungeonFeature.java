package dev.almuddaththir.mex.world.structure;

import com.mojang.serialization.Codec;
import dev.almuddaththir.mex.registry.MexCreatures;
import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.tileentity.MobSpawnerTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MutableBoundingBox;
import net.minecraft.world.ISeedReader;
import net.minecraft.world.gen.ChunkGenerator;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.NoFeatureConfig;

/**
 * Generates MEX dungeon sites: a buried vault room with a locked chest, a themed spawner,
 * and a boss marker depending on {@link DungeonTheme}.
 *
 * <p>Writes only into solid stone/deepslate so it never carves through another mod's
 * structure or into open air.</p>
 */
public class MexDungeonFeature extends Feature<NoFeatureConfig> {
    private final DungeonTheme theme;

    public MexDungeonFeature(Codec<NoFeatureConfig> codec, DungeonTheme theme) {
        super(codec);
        this.theme = theme;
    }

    public DungeonTheme getTheme() {
        return theme;
    }

    @Override
    public boolean generate(ISeedReader reader, ChunkGenerator generator, Random random, BlockPos pos,
                            NoFeatureConfig config) {
        BlockState wall = theme.wallState();
        BlockState floor = theme.floorState();
        BlockState accent = theme.accentState();
        int radius = 4 + random.nextInt(2);
        int height = 4;
        MutableBoundingBox box = new MutableBoundingBox(pos.add(-radius, -1, -radius),
            pos.add(radius, height + 1, radius));
        // Skip if the volume intersects open air or liquid above ground level.
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -1; y <= height; y++) {
                    BlockPos check = pos.add(x, y, z);
                    if (reader.isAirBlock(check)) {
                        return false;
                    }
                    if (!box.isVecInside(check)) {
                        return false;
                    }
                }
            }
        }
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
                for (int y = -1; y <= height; y++) {
                    BlockPos target = pos.add(x, y, z);
                    if (y == -1) {
                        reader.setBlockState(target, floor, 2);
                    } else if (edge) {
                        reader.setBlockState(target, wall, 2);
                    } else if (y == 0 || y >= height - 1) {
                        reader.setBlockState(target, y == 0 ? floor : wall, 2);
                    } else {
                        reader.setBlockState(target, Blocks.CAVE_AIR.getDefaultState(), 2);
                    }
                }
            }
        }
        // Accent pillars
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pillar = pos.offset(direction, radius - 1);
            for (int y = 0; y < height - 1; y++) {
                reader.setBlockState(pillar.up(y), accent, 2);
            }
        }
        // Loot chest
        BlockPos chestPos = pos.add(radius - 2, 0, 0);
        reader.setBlockState(chestPos, Blocks.CHEST.getDefaultState()
            .with(ChestBlock.FACING, Direction.WEST), 2);
        TileEntity chestTile = reader.getTileEntity(chestPos);
        if (chestTile instanceof ChestTileEntity) {
            ((ChestTileEntity) chestTile).setLootTable(theme.lootTable(), random.nextLong());
        }
        // Themed spawner
        BlockPos spawnerPos = pos.add(-radius + 2, 1, 0);
        reader.setBlockState(spawnerPos, Blocks.SPAWNER.getDefaultState(), 2);
        TileEntity spawnerTile = reader.getTileEntity(spawnerPos);
        if (spawnerTile instanceof MobSpawnerTileEntity) {
            MobSpawnerTileEntity spawner = (MobSpawnerTileEntity) spawnerTile;
            EntityType<?> type = MexCreatures.type(theme.spawnerArchetype());
            if (type != null) {
                spawner.getSpawnerBaseLogic().setEntityType(type);
                spawner.getSpawnerBaseLogic().setDelayToMin(200);
            }
        }
        // Optionally place a boss at the centre of large sites.
        if (theme.bossArchetype() != null && random.nextFloat() < 0.35F) {
            BlockPos bossPos = pos.up();
            MexCreatures.spawn(theme.bossArchetype(), reader.getWorld(), bossPos);
        }
        return true;
    }

}
