package dev.almuddaththir.mex.entity.ai;

import dev.almuddaththir.mex.entity.MexBoltEntity;
import dev.almuddaththir.mex.entity.MexCreatureEntity;
import dev.almuddaththir.mex.registry.MexEntities;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.MathHelper;

import java.util.EnumSet;

/**
 * Ranged AI: backs off to a comfortable distance, holds line of sight, and fires a
 * homing-light MEX bolt with a real cooldown and inaccuracy. Runs only on the server.
 */
public class RangedAttackGoal extends Goal {
    private final MexCreatureEntity mob;
    private final double moveSpeed;
    private final int intervalTicks;
    private final float range;
    private int cooldown;
    private int strafeTicks;

    public RangedAttackGoal(MexCreatureEntity mob, double moveSpeed, int intervalTicks, float range) {
        this.mob = mob;
        this.moveSpeed = moveSpeed;
        this.intervalTicks = intervalTicks;
        this.range = range;
        this.setMutexFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean shouldExecute() {
        LivingEntity target = mob.getAttackTarget();
        return target != null && target.isAlive() && mob.getDistanceSq(target) <= range * range;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return shouldExecute();
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getAttackTarget();
        if (target == null) {
            return;
        }
        mob.getLookController().setLookPositionWithEntity(target, 30.0F, 30.0F);
        double distance = mob.getDistanceSq(target);
        double ideal = 6.0D;
        if (distance > 100.0D || distance < 4.0D) {
            mob.getNavigator().tryMoveToEntityLiving(target, moveSpeed);
        } else {
            // Strafe around the target for a few ticks, then pause.
            if (strafeTicks <= 0) {
                strafeTicks = 20 + mob.world.rand.nextInt(20);
                mob.getNavigator().clearPath();
            }
            strafeTicks--;
            if (mob.isOnGround() && mob.world.rand.nextInt(12) == 0) {
                double angle = mob.world.rand.nextDouble() * Math.PI * 2.0D;
                mob.setMotion(Math.cos(angle) * 0.16D, mob.getMotion().y, Math.sin(angle) * 0.16D);
                mob.velocityChanged = true;
            }
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (mob.canEntityBeSeen(target)) {
            fire(target, distance);
            cooldown = intervalTicks;
        }
    }

    private void fire(LivingEntity target, double distance) {
        MexBoltEntity bolt = new MexBoltEntity(MexEntities.BOLT.get(), mob.world, mob);
        double dx = target.getPosX() - mob.getPosX();
        double dy = target.getPosY() + target.getEyeHeight() - 0.4D - bolt.getPosY();
        double dz = target.getPosZ() - mob.getPosZ();
        double horizontal = MathHelper.sqrt(dx * dx + dz * dz);
        float inaccuracy = Math.max(0.0F, 1.0F - (float) (distance / 200.0D)) * 0.12F;
        bolt.shoot(dx, dy + horizontal * 0.10D, dz, 1.35F, inaccuracy);
        mob.world.addEntity(bolt);
        mob.swingArm(net.minecraft.util.Hand.MAIN_HAND);
        mob.playSound(net.minecraft.util.SoundEvents.ENTITY_SKELETON_SHOOT, 0.9F,
            1.0F / (mob.world.rand.nextFloat() * 0.4F + 0.9F));
    }

    @Override
    public void resetTask() {
        cooldown = 10;
        strafeTicks = 0;
    }
}
