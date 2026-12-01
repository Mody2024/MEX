package dev.almuddaththir.mex.entity.ai;

import dev.almuddaththir.mex.entity.MexCreatureEntity;
import dev.almuddaththir.mex.registry.MexCreatures;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/**
 * Summoner behaviour: calls one archetype-appropriate minion with a capped living count,
 * a cooldown, and a spawn-position check so summons cannot appear inside walls.
 */
public class SummonGoal extends Goal {
    private static final int MAX_NEARBY = 6;
    private final MexCreatureEntity mob;
    private final int cooldownTicks;

    public SummonGoal(MexCreatureEntity mob, int cooldownTicks) {
        this.mob = mob;
        this.cooldownTicks = cooldownTicks;
        this.setMutexFlags(EnumSet.of(Flag.LOOK));
    }

    @Override
    public boolean shouldExecute() {
        LivingEntity target = mob.getAttackTarget();
        if (target == null || mob.getSummonCooldown() > 0) {
            return false;
        }
        long nearby = mob.world.getEntitiesWithinAABB(MexCreatureEntity.class,
            mob.getBoundingBox().grow(16.0D)).size();
        return nearby < MAX_NEARBY;
    }

    @Override
    public void startExecuting() {
        MobSummoner.summon(mob);
        mob.setSummonCooldown(cooldownTicks);
        mob.playSound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 1.0F, 0.8F);
    }

    /** Extracted so both the goal and boss logic share one summoning path. */
    public static final class MobSummoner {
        public static void summon(MexCreatureEntity mob) {
            if (mob.world.isRemote) {
                return;
            }
            String archetype = mob.pickSummonArchetype(mob.world.rand);
            for (int attempt = 0; attempt < 6; attempt++) {
                BlockPos pos = mob.getPosition().add(
                    mob.world.rand.nextInt(7) - 3, mob.world.rand.nextInt(3), mob.world.rand.nextInt(7) - 3);
                if (!mob.world.getBlockState(pos).isSolid()
                    && mob.world.getBlockState(pos.down()).isSolid()) {
                    Entity created = MexCreatures.spawn(archetype, mob.world, pos);
                    if (created instanceof MexCreatureEntity) {
                        ((MexCreatureEntity) created).setAttackTarget(mob.getAttackTarget());
                    }
                    return;
                }
            }
        }

        private MobSummoner() {
        }
    }
}
