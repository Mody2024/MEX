package dev.almuddaththir.mex.entity.ai;

import dev.almuddaththir.mex.entity.MexCreatureEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.vector.Vector3d;

import java.util.EnumSet;

/**
 * Pounce attack: crouches, then launches at the target with a real velocity impulse,
 * damaging on contact. Cooldown prevents permanent flight.
 */
public class LeapAttackGoal extends Goal {
    private final MexCreatureEntity mob;
    private final double speed;
    private final int cooldownTicks;
    private LivingEntity target;
    private int cooldown;
    private int windup;

    public LeapAttackGoal(MexCreatureEntity mob, double speed, int cooldownTicks) {
        this.mob = mob;
        this.speed = speed;
        this.cooldownTicks = cooldownTicks;
        this.setMutexFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    @Override
    public boolean shouldExecute() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        target = mob.getAttackTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        double distance = mob.getDistanceSq(target);
        return distance > 4.0D && distance < 144.0D && mob.isOnGround();
    }

    @Override
    public void startExecuting() {
        windup = 6;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return target != null && target.isAlive() && (windup > 0 || !mob.isOnGround());
    }

    @Override
    public void tick() {
        if (target == null) {
            return;
        }
        mob.getLookController().setLookPositionWithEntity(target, 30.0F, 30.0F);
        mob.faceEntity(target, 30.0F, 30.0F);
        if (windup > 0) {
            windup--;
            if (windup == 0) {
                Vector3d direction = new Vector3d(target.getPosX() - mob.getPosX(),
                    0.0D, target.getPosZ() - mob.getPosZ()).normalize();
                double distance = Math.sqrt(mob.getDistanceSq(target));
                double power = Math.min(1.4D, 0.42D + distance * 0.055D) * speed;
                mob.setMotion(direction.x * power, 0.44D, direction.z * power);
                mob.velocityChanged = true;
            }
        } else if (mob.getDistanceSq(target) < 3.4D) {
            mob.attackEntityAsMob(target);
            target.applyKnockback(0.35F, mob.getPosX() - target.getPosX(),
                mob.getPosZ() - target.getPosZ());
        }
    }

    @Override
    public void resetTask() {
        cooldown = cooldownTicks;
        windup = 0;
        target = null;
    }
}
