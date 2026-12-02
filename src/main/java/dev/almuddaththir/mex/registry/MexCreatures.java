package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.entity.BossArchetypes;
import dev.almuddaththir.mex.entity.BossEntity;
import dev.almuddaththir.mex.entity.MexCreatureEntity;
import dev.almuddaththir.mex.entity.MobArchetype;
import dev.almuddaththir.mex.entity.MobArchetypes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;
import net.minecraftforge.fml.RegistryObject;

/**
 * Registers one {@link EntityType} per archetype, with real attribute maps and sized
 * hitboxes derived from the archetype data.
 */
public final class MexCreatures {
    private static final Map<String, RegistryObject<EntityType<MexCreatureEntity>>> TYPES =
        new LinkedHashMap<>();

    static {
        for (MobArchetype archetype : MobArchetypes.all()) {
            final String id = archetype.id;
            RegistryObject<EntityType<MexCreatureEntity>> object = MexEntities.ENTITIES.register(id,
                () -> EntityType.Builder
                    .<MexCreatureEntity>create((type, world) -> BossArchetypes.isBoss(id)
                            ? new BossEntity(type, world, id)
                            : new MexCreatureEntity(type, world, id),
                        EntityClassification.MONSTER)
                    .size((float) archetype.width, (float) archetype.height)
                    .trackingRange(BossArchetypes.isBoss(id) ? 8 : 5)
                    .updateInterval(BossArchetypes.isBoss(id) ? 2 : 3)
                    .build(new ResourceLocation(Mex.MOD_ID, id).toString()));
            TYPES.put(id, object);
        }
    }

    /** Force static archetype registration while Forge registries are still open. */
    public static void initialize() {
        // Class initialization runs the archetype registration block above.
    }

    public static EntityType<MexCreatureEntity> type(String id) {
        RegistryObject<EntityType<MexCreatureEntity>> object = TYPES.get(id);
        return object == null ? null : object.get();
    }

    public static boolean isRegistered(String id) {
        return TYPES.containsKey(id);
    }

    public static List<String> ids() {
        return new ArrayList<>(TYPES.keySet());
    }

    /** Spawns an archetype in the world; used by summoners, spawners and structures. */
    public static Entity spawn(String archetypeId, World world, BlockPos pos) {
        EntityType<MexCreatureEntity> type = type(archetypeId);
        if (type == null) {
            return null;
        }
        MexCreatureEntity entity = type.create(world);
        if (entity == null) {
            return null;
        }
        entity.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
            world.rand.nextFloat() * 360.0F, 0.0F);
        if (world instanceof net.minecraft.world.server.ServerWorld) {
            net.minecraft.world.server.ServerWorld server = (net.minecraft.world.server.ServerWorld) world;
            entity.onInitialSpawn(server, server.getDifficultyForLocation(pos),
                SpawnReason.MOB_SUMMONED, null, null);
        }
        world.addEntity(entity);
        return entity;
    }

    /** Full spawn-rule check shared by all MEX creatures. */
    public static boolean canSpawnOrSpawner(EntityType<?> type, IWorld world, SpawnReason reason, BlockPos pos,
                                            java.util.Random random) {
        return pos.getY() > 0 && pos.getY() < 200 && world.getBlockState(pos.down()).isSolid();
    }

    private MexCreatures() {
    }
}
