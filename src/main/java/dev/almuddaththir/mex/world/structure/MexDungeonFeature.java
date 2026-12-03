package dev.almuddaththir.mex.world.structure;

import com.mojang.serialization.Codec;
import dev.almuddaththir.mex.registry.MexCreatures;
import java.util.ArrayList;
import java.util.List;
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
 * Generates a developed, three-stage MEX dungeon.
 *
 * <p>Layout, along one randomly chosen horizontal axis:</p>
 * <pre>
 *   antechamber (r3) -> corridor -> great hall (r5) -> corridor -> boss arena (r6)
 *                                      |   |
 *                              side wing   side wing (r3)
 * </pre>
 *
 * <p>Progression is deliberate rather than decorative. The antechamber holds one guarded
 * chest and a slow spawner; the great hall is the main fight and holds two chests plus a
 * faster spawner; the side wings are optional risk/reward rooms; the arena is larger, has a
 * pillared hall, its own delayed boss spawner and the best loot. Lighting, doorway arches and
 * chest facing are all placed, so a player can read the route in the dark.</p>
 *
 * <p>The entire footprint is validated before a single block is written, so a rejected site
 * never leaves a half-built ruin, and nothing is carved through caves or fluids. Chests use
 * vanilla's static loot hook, which is what Lootr 1.16.5 patches for per-player loot.</p>
 */
public class MexDungeonFeature extends Feature<NoFeatureConfig> {
    private static final int ROOM_HEIGHT = 5;
    private static final int ARENA_HEIGHT = 7;

    private static final int ANTECHAMBER_RADIUS = 3;
    private static final int HALL_RADIUS = 5;
    private static final int WING_RADIUS = 3;
    private static final int ARENA_RADIUS = 6;

    private static final int HALL_DISTANCE = 12;
    private static final int WING_DISTANCE = 9;
    private static final int ARENA_DISTANCE = 26;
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
    public boolean generate(ISeedReader reader, ChunkGenerator generator, Random random,
                            BlockPos pos, NoFeatureConfig config) {
        Direction axis = Direction.Plane.HORIZONTAL.random(random);
        Direction side = axis.rotateY();
        int hallSide = random.nextBoolean() ? 1 : -1;

        BlockPos antechamber = pos;
        BlockPos hall = pos.offset(axis, HALL_DISTANCE);
        BlockPos wingA = hall.offset(side, WING_DISTANCE * hallSide);
        BlockPos wingB = hall.offset(side, -WING_DISTANCE * hallSide);
        BlockPos arena = pos.offset(axis, ARENA_DISTANCE);

        // ---- Validate the whole footprint before touching the world. ----
        List<BlockPos> rooms = new ArrayList<>();
        if (!validateRoom(reader, antechamber, ANTECHAMBER_RADIUS, ROOM_HEIGHT)) {
            return false;
        }
        rooms.add(antechamber);
        if (!validateRoom(reader, hall, HALL_RADIUS, ROOM_HEIGHT)) {
            return false;
        }
        if (!validateRoom(reader, wingA, WING_RADIUS, ROOM_HEIGHT)
                || !validateRoom(reader, wingB, WING_RADIUS, ROOM_HEIGHT)) {
            return false;
        }
        if (!validateRoom(reader, arena, ARENA_RADIUS, ARENA_HEIGHT)) {
            return false;
        }
        if (!validateCorridor(reader, pos, axis, ANTECHAMBER_RADIUS, HALL_DISTANCE - HALL_RADIUS,
                ROOM_HEIGHT)) {
            return false;
        }
        if (!validateCorridor(reader, hall, side, HALL_RADIUS, WING_DISTANCE - WING_RADIUS,
                ROOM_HEIGHT)) {
            return false;
        }
        if (!validateCorridor(reader, hall, side.getOpposite(), HALL_RADIUS,
                WING_DISTANCE - WING_RADIUS, ROOM_HEIGHT)) {
            return false;
        }
        if (!validateCorridor(reader, pos, axis, HALL_DISTANCE + HALL_RADIUS,
                ARENA_DISTANCE - ARENA_RADIUS, ARENA_HEIGHT)) {
            return false;
        }

        BlockState wall = theme.wallState();
        BlockState floor = theme.floorState();
        BlockState ceiling = theme.ceilingState();
        BlockState accent = theme.accentState();

        // ---- Stage 1: guarded antechamber. ----
        buildRoom(reader, antechamber, ANTECHAMBER_RADIUS, ROOM_HEIGHT, wall, floor, accent,
            ceiling);
        placeDoorway(reader, antechamber.offset(axis, ANTECHAMBER_RADIUS), axis, ROOM_HEIGHT,
            accent);
        placeChest(reader, random, antechamber.offset(axis.getOpposite(), ANTECHAMBER_RADIUS - 1)
            .offset(side, ANTECHAMBER_RADIUS - 1), axis.getOpposite());
        placeSpawner(reader, antechamber.offset(side.getOpposite(), 1).up(1),
            theme.spawnerArchetype(), 600);
        placeTorches(reader, antechamber, ANTECHAMBER_RADIUS, accent);

        // ---- Stage 2: great hall plus two optional wings. ----
        buildCorridor(reader, pos, axis, ANTECHAMBER_RADIUS, HALL_DISTANCE - HALL_RADIUS,
            ROOM_HEIGHT, wall, floor, ceiling);
        // Open the thresholds first: a corridor that stops at the wall reads as a dead end.
        carveDoorway(reader, hall.offset(axis.getOpposite(), HALL_RADIUS), axis, ROOM_HEIGHT);
        carveDoorway(reader, hall.offset(axis, HALL_RADIUS), axis, ROOM_HEIGHT);
        buildRoom(reader, hall, HALL_RADIUS, ROOM_HEIGHT, wall, floor, accent, ceiling);
        placeDoorway(reader, hall.offset(axis, HALL_RADIUS), axis, ROOM_HEIGHT, accent);
        placeDoorway(reader, hall.offset(axis.getOpposite(), HALL_RADIUS), axis, ROOM_HEIGHT,
            accent);
        for (int corner = 0; corner < 4; corner++) {
            BlockPos chestPos = hall
                .offset(corner < 2 ? axis : axis.getOpposite(), HALL_RADIUS - 1)
                .offset(corner % 2 == 0 ? side : side.getOpposite(), HALL_RADIUS - 1);
            if (corner < 2) {
                placeEliteChest(reader, random, chestPos,
                    corner % 2 == 0 ? side.getOpposite() : side);
            }
        }
        placeSpawner(reader, hall.up(1), theme.spawnerArchetype(), 300);
        placePillars(reader, hall, HALL_RADIUS, ROOM_HEIGHT, wall, accent);
        placeTorches(reader, hall, HALL_RADIUS, accent);

        buildCorridor(reader, hall, side, HALL_RADIUS, WING_DISTANCE - WING_RADIUS, ROOM_HEIGHT,
            wall, floor, ceiling);
        buildCorridor(reader, hall, side.getOpposite(), HALL_RADIUS,
            WING_DISTANCE - WING_RADIUS, ROOM_HEIGHT, wall, floor, ceiling);
        carveDoorway(reader, hall.offset(side, HALL_RADIUS), side, ROOM_HEIGHT);
        carveDoorway(reader, hall.offset(side.getOpposite(), HALL_RADIUS), side, ROOM_HEIGHT);
        carveDoorway(reader, pos.offset(axis, HALL_DISTANCE + HALL_RADIUS), axis, ARENA_HEIGHT);
        carveDoorway(reader, pos.offset(axis, ANTECHAMBER_RADIUS), axis, ROOM_HEIGHT);
        for (BlockPos wing : new BlockPos[] {wingA, wingB}) {
            carveDoorway(reader, wing, side, ROOM_HEIGHT);
            carveDoorway(reader, wing, side.getOpposite(), ROOM_HEIGHT);
            buildRoom(reader, wing, WING_RADIUS, ROOM_HEIGHT, wall, floor, accent, ceiling);
            placeDoorway(reader, wing.offset(side, hallSide > 0 ? -WING_RADIUS : WING_RADIUS),
                side, ROOM_HEIGHT, accent);
            placeChest(reader, random, wing.offset(axis, WING_RADIUS - 1)
                .offset(side.getOpposite(), WING_RADIUS - 1), axis.getOpposite());
            placeSpawner(reader, wing.up(1), theme.spawnerArchetype(), 400);
            placeTorches(reader, wing, WING_RADIUS, accent);
        }

        // ---- Stage 3: boss arena. ----
        buildCorridor(reader, pos, axis, HALL_DISTANCE + HALL_RADIUS,
            ARENA_DISTANCE - ARENA_RADIUS, ARENA_HEIGHT, wall, floor, ceiling);
        buildRoom(reader, arena, ARENA_RADIUS, ARENA_HEIGHT, wall, floor, accent, ceiling);
        placeDoorway(reader, arena.offset(axis.getOpposite(), ARENA_RADIUS), axis, ARENA_HEIGHT,
            accent);
        placePillars(reader, arena, ARENA_RADIUS, ARENA_HEIGHT, wall, accent);
        placeTorches(reader, arena, ARENA_RADIUS, accent);
        for (int corner = 0; corner < 2; corner++) {
            BlockPos chestPos = arena
                .offset(axis, ARENA_RADIUS - 1)
                .offset(corner == 0 ? side : side.getOpposite(), ARENA_RADIUS - 2);
            placeEliteChest(reader, random, chestPos, axis.getOpposite());
        }
        boolean bossEncounter = dev.almuddaththir.mex.MexConfig.COMMON.bossesEnabled.get()
            && theme.bossArchetype() != null;
        placeSpawner(reader, arena.offset(axis, 1).up(1),
            bossEncounter ? theme.bossArchetype() : theme.spawnerArchetype(),
            bossEncounter ? 1200 : 400);
        return true;
    }

    // ------------------------------------------------------------------ validation

    private static boolean validateRoom(ISeedReader reader, BlockPos center, int radius,
                                        int height) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos column = center.add(dx, 0, dz);
                for (int y = -1; y <= height; y++) {
                    BlockPos check = column.up(y);
                    if (!reader.getBlockState(check).getMaterial().isSolid()
                            || !reader.getFluidState(check).isEmpty()) {
                        return false;
                    }
                    if (y == -1 && check.getY() <= 0) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean validateCorridor(ISeedReader reader, BlockPos start, Direction axis,
                                            int fromDistance, int toDistance, int height) {
        Direction side = axis.rotateY();
        for (int distance = fromDistance; distance <= toDistance; distance++) {
            BlockPos center = start.offset(axis, distance);
            for (int lateral = -CORRIDOR_HALF_WIDTH; lateral <= CORRIDOR_HALF_WIDTH; lateral++) {
                BlockPos column = center.offset(side, lateral);
                for (int y = -1; y <= height; y++) {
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

    // ------------------------------------------------------------------ building

    private static void buildRoom(ISeedReader reader, BlockPos center, int radius, int height,
                                  BlockState wall, BlockState floor, BlockState accent,
                                  BlockState ceiling) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean edge = Math.abs(dx) == radius || Math.abs(dz) == radius;
                for (int y = -1; y <= height; y++) {
                    BlockPos target = center.add(dx, y, dz);
                    if (y == -1) {
                        reader.setBlockState(target, floor, 2);
                    } else if (y == 0) {
                        // A patterned floor reads as architecture instead of a flat slab.
                        boolean trim = (Math.abs(dx) == radius - 1 && Math.abs(dz) == radius - 1);
                        reader.setBlockState(target, trim ? accent : floor, 2);
                    } else if (y == height) {
                        // The ceiling is the theme's own block, so a chamber is identifiable as
                        // that place from the inside (the Codex uses it as the discovery signal).
                        reader.setBlockState(target, ceiling, 2);
                    } else if (edge) {
                        reader.setBlockState(target, wall, 2);
                    } else {
                        reader.setBlockState(target, Blocks.CAVE_AIR.getDefaultState(), 2);
                    }
                }
            }
        }
    }

    private static void buildCorridor(ISeedReader reader, BlockPos start, Direction axis,
                                      int fromDistance, int toDistance, int height,
                                      BlockState wall, BlockState floor, BlockState ceiling) {
        Direction side = axis.rotateY();
        for (int distance = fromDistance; distance <= toDistance; distance++) {
            BlockPos center = start.offset(axis, distance);
            for (int lateral = -CORRIDOR_HALF_WIDTH; lateral <= CORRIDOR_HALF_WIDTH; lateral++) {
                BlockPos column = center.offset(side, lateral);
                boolean sideWall = Math.abs(lateral) == CORRIDOR_HALF_WIDTH;
                for (int y = -1; y <= height; y++) {
                    BlockPos target = column.up(y);
                    if (y == -1 || y == 0) {
                        reader.setBlockState(target, floor, 2);
                    } else if (y == height) {
                        reader.setBlockState(target, ceiling, 2);
                    } else if (sideWall) {
                        reader.setBlockState(target, wall, 2);
                    } else {
                        reader.setBlockState(target, Blocks.CAVE_AIR.getDefaultState(), 2);
                    }
                }
            }
        }
    }

    /** Cuts the walkable opening of a threshold through an existing wall. */
    private static void carveDoorway(ISeedReader reader, BlockPos center, Direction axis,
                                     int height) {
        Direction side = axis.rotateY();
        for (int lateral = -CORRIDOR_HALF_WIDTH; lateral <= CORRIDOR_HALF_WIDTH; lateral++) {
            for (int y = 1; y <= 2; y++) {
                reader.setBlockState(center.offset(side, lateral).up(y),
                    Blocks.CAVE_AIR.getDefaultState(), 2);
            }
        }
    }

    /** An accent arch marks every threshold so the route is legible from inside a room. */
    private static void placeDoorway(ISeedReader reader, BlockPos center, Direction axis,
                                     int height, BlockState accent) {
        Direction side = axis.rotateY();
        for (int lateral = -CORRIDOR_HALF_WIDTH - 1; lateral <= CORRIDOR_HALF_WIDTH + 1;
             lateral++) {
            for (int y = 1; y <= height - 1; y++) {
                boolean opening = Math.abs(lateral) <= CORRIDOR_HALF_WIDTH && y <= 2;
                if (opening) {
                    continue;
                }
                if (Math.abs(lateral) == CORRIDOR_HALF_WIDTH + 1 || y == height - 1) {
                    reader.setBlockState(center.offset(side, lateral).up(y), accent, 2);
                }
            }
        }
    }

    /** Corner columns with accent capitals, giving the arena a deliberate silhouette. */
    private static void placePillars(ISeedReader reader, BlockPos center, int radius, int height,
                                     BlockState wall, BlockState accent) {
        int inset = radius - 2;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                BlockPos base = center.add(sx * inset, 0, sz * inset);
                for (int y = 1; y <= height - 1; y++) {
                    boolean capital = y == height - 1;
                    reader.setBlockState(base.up(y), capital ? accent : wall, 2);
                }
            }
        }
    }

    /** Ceiling lights on a fixed grid; the accent block doubles as the theme's lamp. */
    private static void placeTorches(ISeedReader reader, BlockPos center, int radius,
                                     BlockState accent) {
        int step = radius >= 5 ? 3 : 2;
        for (int dx = -radius + 1; dx <= radius - 1; dx += step) {
            for (int dz = -radius + 1; dz <= radius - 1; dz += step) {
                BlockPos column = center.add(dx, 0, dz);
                if (!reader.getBlockState(column.up(1)).isAir()) {
                    continue;
                }
                reader.setBlockState(column.up(1), accent, 2);
            }
        }
    }

    /** Starter chest: the antechamber and the optional side wings. */
    private void placeChest(ISeedReader reader, Random random, BlockPos pos, Direction facing) {
        placeChest(reader, random, pos, facing, theme.lootTable());
    }

    /** Progression chest: the great hall and the boss arena. */
    private void placeEliteChest(ISeedReader reader, Random random, BlockPos pos,
                                 Direction facing) {
        placeChest(reader, random, pos, facing, theme.eliteLootTable());
    }

    private void placeChest(ISeedReader reader, Random random, BlockPos pos, Direction facing,
                            net.minecraft.util.ResourceLocation lootTable) {
        BlockState chest = Blocks.CHEST.getDefaultState();
        if (chest.hasProperty(ChestBlock.FACING)) {
            chest = chest.with(ChestBlock.FACING, facing);
        }
        reader.setBlockState(pos, chest, 2);
        // Vanilla's static hook is what Lootr 1.16.5 patches for per-player loot.
        LockableLootTileEntity.setLootTable(reader, random, pos, lootTable);
    }

    private static void placeSpawner(ISeedReader reader, BlockPos pos,
                                     String archetypeId, int delay) {
        if (archetypeId == null) {
            return;
        }
        EntityType<?> type = MexCreatures.type(archetypeId);
        if (type == null) {
            return;
        }
        reader.setBlockState(pos, Blocks.SPAWNER.getDefaultState(), 2);
        TileEntity tile = reader.getTileEntity(pos);
        if (tile instanceof MobSpawnerTileEntity) {
            MobSpawnerTileEntity spawner = (MobSpawnerTileEntity) tile;
            spawner.getSpawnerBaseLogic().setEntityType(type);
            spawner.getSpawnerBaseLogic().setDelayToMin(delay);
        }
    }
}
