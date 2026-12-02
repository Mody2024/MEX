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
import net.minecraft.world.ISeedReader;
import net.minecraft.world.gen.ChunkGenerator;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.NoFeatureConfig;

/**
 * Generates a connected MEX dungeon: a central vault plus two or three side chambers.
 *
 * <p>Each branch has a short, three-wide corridor and its own themed room. The main
 * chamber keeps the vanilla loot-table chest and spawner. Lootr 1.16.5 hooks the static
 * LockableLootTileEntity placement method used here, so dungeon loot remains personal
 * when Lootr is installed without making it a hard dependency.</p>
 *
 * <p>All planned volumes are checked before any blocks are changed. This prevents a
 * failed branch from leaving a half-built structure and avoids carving through caves,
 * open air, or fluids.</p>
 */
public class MexDungeonFeature extends Feature<NoFeatureConfig> {
    private static final int CHAMBER_RADIUS = 2;
    private static final int CHAMBER_DISTANCE = 4;
    private static final int CORRIDOR_HALF_WIDTH = 1;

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
        Direction[] directions = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (int i = directions.length - 1; i > 0; i--) {
            int swap = random.nextInt(i + 1);
            Direction temp = directions[i];
            directions[i] = directions[swap];
            directions[swap] = temp;
        }
        int branchCount = 2 + random.nextInt(2);

        // Validate the central vault first.
        if (!isSolidVolume(reader, pos, -radius, radius, -radius, radius, -1, height)) {
            return false;
        }

        // Validate every branch before placing anything; no partial dungeons are left behind.
        for (int i = 0; i < branchCount; i++) {
            Direction direction = directions[i];
            BlockPos chamber = pos.offset(direction, radius + CHAMBER_DISTANCE);
            if (!isSolidVolume(reader, chamber, -CHAMBER_RADIUS, CHAMBER_RADIUS,
                    -CHAMBER_RADIUS, CHAMBER_RADIUS, -1, height)) {
                return false;
            }
            Direction side = direction.rotateY();
            for (int distance = radius - 1; distance <= radius + CHAMBER_DISTANCE - CHAMBER_RADIUS;
                 distance++) {
                BlockPos corridorCenter = pos.offset(direction, distance);
                if (!isSolidVolume(reader, corridorCenter, 0, 0,
                        -CORRIDOR_HALF_WIDTH, CORRIDOR_HALF_WIDTH, -1, height, side)) {
                    return false;
                }
            }
        }

        buildRoom(reader, pos, radius, height, wall, floor);
        for (int y = 0; y < height - 1; y++) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                reader.setBlockState(pos.offset(direction, radius - 1).up(y), accent, 2);
            }
        }

        for (int i = 0; i < branchCount; i++) {
            Direction direction = directions[i];
            BlockPos chamber = pos.offset(direction, radius + CHAMBER_DISTANCE);
            buildRoom(reader, chamber, CHAMBER_RADIUS, height, wall, floor);
            buildCorridor(reader, pos, direction, radius, height, wall, floor);
            // A small accent marker makes the branch entrance readable in the dark.
            reader.setBlockState(chamber.up(1).offset(direction.getOpposite(), CHAMBER_RADIUS - 1),
                accent, 2);
        }

        // Vanilla's static placement hook is intentionally used for Lootr compatibility.
        BlockPos chestPos = pos.add(radius - 2, 0, 0);
        reader.setBlockState(chestPos, Blocks.CHEST.getDefaultState()
            .with(ChestBlock.FACING, Direction.WEST), 2);
        LockableLootTileEntity.setLootTable(reader, random, chestPos, theme.lootTable());

        BlockPos spawnerPos = pos.add(-radius + 2, 1, 0);
        reader.setBlockState(spawnerPos, Blocks.SPAWNER.getDefaultState(), 2);
        TileEntity spawnerTile = reader.getTileEntity(spawnerPos);
        if (spawnerTile instanceof MobSpawnerTileEntity) {
            MobSpawnerTileEntity spawner = (MobSpawnerTileEntity) spawnerTile;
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

    private static boolean isSolidVolume(ISeedReader reader, BlockPos center,
            int minX, int maxX, int minZ, int maxZ, int minY, int maxY) {
        return isSolidVolume(reader, center, minX, maxX, minZ, maxZ, minY, maxY, null);
    }

    private static boolean isSolidVolume(ISeedReader reader, BlockPos center,
            int minX, int maxX, int minZ, int maxZ, int minY, int maxY, Direction axis) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockPos column = axis == null ? center.add(x, 0, z)
                    : center.offset(axis, x).offset(axis.rotateY(), z);
                for (int y = minY; y <= maxY; y++) {
                    BlockPos check = column.up(y);
                    if (!reader.getBlockState(check).getMaterial().isSolid()
                            || !reader.getFluidState(check).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static void buildRoom(ISeedReader reader, BlockPos center, int radius, int height,
            BlockState wall, BlockState floor) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
                for (int y = -1; y <= height; y++) {
                    BlockPos target = center.add(x, y, z);
                    if (y == -1 || y == 0) {
                        reader.setBlockState(target, floor, 2);
                    } else if (edge || y >= height - 1) {
                        reader.setBlockState(target, wall, 2);
                    } else {
                        reader.setBlockState(target, Blocks.CAVE_AIR.getDefaultState(), 2);
                    }
                }
            }
        }
    }

    private static void buildCorridor(ISeedReader reader, BlockPos origin, Direction direction,
            int radius, int height, BlockState wall, BlockState floor) {
        Direction side = direction.rotateY();
        int end = radius + CHAMBER_DISTANCE - CHAMBER_RADIUS;
        for (int distance = radius - 1; distance <= end; distance++) {
            BlockPos center = origin.offset(direction, distance);
            for (int lateral = -CORRIDOR_HALF_WIDTH; lateral <= CORRIDOR_HALF_WIDTH; lateral++) {
                BlockPos column = center.offset(side, lateral);
                boolean sideWall = Math.abs(lateral) == CORRIDOR_HALF_WIDTH;
                for (int y = -1; y <= height; y++) {
                    BlockPos target = column.up(y);
                    if (y == -1 || y == 0) {
                        reader.setBlockState(target, floor, 2);
                    } else if (sideWall || y >= height - 1) {
                        reader.setBlockState(target, wall, 2);
                    } else {
                        reader.setBlockState(target, Blocks.CAVE_AIR.getDefaultState(), 2);
                    }
                }
            }
        }
    }
}
