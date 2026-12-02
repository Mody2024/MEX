package dev.almuddaththir.mex.world.structure;

import com.mojang.serialization.Codec;
import dev.almuddaththir.mex.registry.MexCreatures;
import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.tileentity.LockableLootTileEntity;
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
 * Generates MEX dungeon sites: a buried vault room with a vanilla loot-table chest,
 * a themed spawner, and an optional boss encounter.
 *
 * <p>The chest is created as vanilla and receives its loot through the static
 * {@link LockableLootTileEntity#setLootTable(net.minecraft.world.IBlockReader, Random, BlockPos, net.minecraft.util.ResourceLocation)}
 * hook. Lootr 1.16.5 specifically hooks this vanilla method to replace generated chests
 * with per-player containers. Calling the tile entity's instance setter bypasses that hook.
 * MEX has no compile-time Lootr dependency, so the same dungeon works without Lootr.</p>
 *
 * <p>Writes only into solid terrain so it avoids carving through open air or liquids.</p>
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
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -1; y <= height; y++) {
                    BlockPos check = pos.add(x, y, z);
                    if (reader.isAirBlock(check) || !box.isVecInside(check)) {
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
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pillar = pos.offset(direction, radius - 1);
            for (int y = 0; y < height - 1; y++) {
                reader.setBlockState(pillar.up(y), accent, 2);
            }
        }

        // Use vanilla's static placement hook: Lootr 1.16.5 intercepts this exact method.
        BlockPos chestPos = pos.add(radius - 2, 0, 0);
        reader.setBlockState(chestPos, Blocks.CHEST.getDefaultState()
            .with(ChestBlock.FACING, Direction.WEST), 2);
        LockableLootTileEntity.setLootTable(reader, random, chestPos, theme.lootTable());

        BlockPos spawnerPos = pos.add(-radius + 2, 1, 0);
        reader.setBlockState(spawnerPos, Blocks.SPAWNER.getDefaultState(), 2);
        TileEntity spawnerTile = reader.getTileEntity(spawnerPos);
        if (spawnerTile instanceof MobSpawnerTileEntity) {
            MobSpawnerTileEntity spawner = (MobSpawnerTileEntity) spawnerTile;
            // Configure the boss as the chamber spawner's mob instead of inserting an
            // entity directly while the chunk is being generated. This avoids unsafe
            // entity insertion during worldgen and keeps the encounter naturally gated.
            boolean bossEncounter = dev.almuddaththir.mex.MexConfig.COMMON.bossesEnabled.get()
                && theme.bossArchetype() != null && random.nextFloat() < 0.35F;
            String encounterId = bossEncounter ? theme.bossArchetype() : theme.spawnerArchetype();
            EntityType<?> type = MexCreatures.type(encounterId);
            if (type != null) {
                spawner.getSpawnerBaseLogic().setEntityType(type);
                spawner.getSpawnerBaseLogic().setDelayToMin(bossEncounter ? 1200 : 200);
            }
        }
        return true;
    }
}
