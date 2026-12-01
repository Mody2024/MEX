package dev.almuddaththir.mex.entity.ai;

import dev.almuddaththir.mex.entity.MexCreatureEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;

import java.util.EnumSet;

/**
 * Burrower behaviour: the creature disappears below ground, moves toward its target,
 * then erupts underneath them. Only usable in solid ground, so it cannot be abused in
 * the air, and it timers out so a stuck burrower resurfaces.
 */
public class BurrowGoal extends Goal {
    private final MexCreatureEntity mob;
    private int phase;      // 0 idle, 1 burrowed, 2 erupting
    private int timer;
    private LivingEntity target;

    public BurrowGoal(MexCreatureEntity mob) {
        this.mob = mob;
        this.setMutexFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
    }

    @Override
    public boolean shouldExecute() {
        if (!(mob.world instanceof ServerWorld)) {
            return false;
        }
        target = mob.getAttackTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        double distance = mob.getDistanceSq(target);
        return distance > 9.0D && distance < 400.0D && mob.isOnGround() && phase == 0;
    }

    @Override
    public void startExecuting() {
        phase = 1;
        timer = 50;
        mob.setInvisible(true);
        mob.setNoGravity(false);
    }

    @Override
    public boolean shouldContinueExecuting() {
        return phase != 0 && target != null && target.isAlive() && timer > 0;
    }

    @Override
    public void tick() {
        if (target == null) {
            return;
        }
        timer--;
        if (phase == 1) {
            // Glide under the surface toward the target without falling through the world.
            Vector3d towards = new Vector3d(target.getPosX() - mob.getPosX(), 0.0D,
                target.getPosZ() - mob.getPosZ()).normalize().scale(0.18D);
            mob.setMotion(towards.x, -0.02D, towards.z);
            mob.velocityChanged = true;
            BlockPos below = mob.getPosition().down();
            if (!mob.world.getBlockState(below).isSolid()) {
                phase = 2;
                timer = 12;
            }
            if (mob.getDistanceSq(target) < 5.0D) {
                phase = 2;
                timer = 20;
            }
        } else if (phase == 2) {
            mob.setInvisible(false);
            mob.setMotion(0.0D, 0.62D, 0.0D);
            mob.velocityChanged = true;
            if (mob.getDistanceSq(target) < 6.0D) {
                mob.attackEntityAsMob(target);
                timer = 0;
            }
        }
    }

    @Override
    public void resetTask() {
        phase = 0;
        mob.setInvisible(false);
        target = null;
    }
}
