package dev.almuddaththir.mex.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/**
 * Shared, server-safe combat maths used by every MEX weapon.
 *
 * <p>Everything here runs on the logical server. Client code never calls these
 * methods to decide damage.</p>
 */
public final class WeaponUtil {
    /**
     * Re-entrancy guard. Applying MEX damage calls {@code LivingEntity#attackEntityFrom},
     * which fires another {@code LivingAttackEvent} with the same player as the source.
     * The combat handler must ignore those nested events, otherwise the first weapon hit
     * recurses until the stack overflows.
     */
    private static final ThreadLocal<int[]> STRIKE_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private WeaponUtil() {
    }

    /** True while MEX is applying its own damage and must not resolve the event again. */
    public static boolean isResolvingStrike() {
        return STRIKE_DEPTH.get()[0] > 0;
    }

    /**
     * Finds living targets in a forward cone from the player's eyes.
     *
     * @param reach   maximum distance in blocks
     * @param minDot  minimum dot product between look vector and target direction
     */
    public static List<LivingEntity> collectTargetsInCone(PlayerEntity player, double reach, float minDot) {
        List<LivingEntity> result = new ArrayList<>();
        Vector3d eye = player.getPositionVec().add(0.0D, player.getEyeHeight(), 0.0D);
        Vector3d look = player.getLookVec();
        AxisAlignedBB box = player.getBoundingBox().grow(reach, reach * 0.7D, reach);
        for (LivingEntity candidate : player.world.getEntitiesWithinAABB(LivingEntity.class, box)) {
            if (candidate == player || !candidate.isAlive() || candidate.isSpectator()
                || !player.canAttack(candidate)) {
                continue;
            }
            Vector3d center = candidate.getBoundingBox().getCenter();
            Vector3d offset = center.subtract(eye);
            double distance = offset.length();
            if (distance > reach || distance < 0.05D) {
                continue;
            }
            Vector3d direction = offset.scale(1.0D / distance);
            if (look.dotProduct(direction) < minDot) {
                continue;
            }
            if (!player.canEntityBeSeen(candidate)) {
                continue;
            }
            result.add(candidate);
        }
        result.sort((a, b) -> Double.compare(a.getDistanceSq(player), b.getDistanceSq(player)));
        return result;
    }

    /**
     * Applies damage taking MEX armor penetration, stagger, and knockback into account.
     *
     * <p>Armor penetration bypasses a slice of the target's armor by appending a partial
     * bypass damage event after the main hit. This keeps vanilla damage handling,
     * enchantments, and death messages intact.</p>
     */
    public static StrikeResult applyWeaponDamage(PlayerEntity attacker, LivingEntity target,
                                                 float rawDamage, double armorPen, double stagger,
                                                 float baseWeaponDamage, float knockback,
                                                 Random random) {
        int[] depth = STRIKE_DEPTH.get();
        depth[0]++;
        try {
            return applyWeaponDamage0(attacker, target, rawDamage, armorPen, stagger,
                baseWeaponDamage, knockback, random);
        } finally {
            depth[0]--;
        }
    }

    private static StrikeResult applyWeaponDamage0(PlayerEntity attacker, LivingEntity target,
                                                   float rawDamage, double armorPen, double stagger,
                                                   float baseWeaponDamage, float knockback,
                                                   Random random) {
        float mainDamage = (float) (rawDamage * (1.0D - armorPen * 0.55D));
        boolean applied = target.attackEntityFrom(DamageSource.causePlayerDamage(attacker), mainDamage);
        if (!applied) {
            return new StrikeResult(false, 0.0F, false);
        }
        float total = Math.max(0.0F, mainDamage);
        if (armorPen > 0.0D) {
            float bonus = (float) (rawDamage * armorPen * 0.55D);
            if (bonus > 0.05F) {
                target.hurtResistantTime = 0; // allow a small follow-up pierce tick
                boolean pierced = target.attackEntityFrom(
                    DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), bonus);
                if (pierced) {
                    total += bonus;
                }
            }
        }

        // Stagger: heavy weapons briefly slow and nauseate to sell the impact.
        if (stagger >= 0.25D && target.isAlive()) {
            int duration = (int) Math.min(60.0D, 8.0D + stagger * 45.0D);
            target.addPotionEffect(new EffectInstance(Effects.SLOWNESS, duration, 0));
            if (stagger >= 0.5D) {
                target.addPotionEffect(new EffectInstance(Effects.MINING_FATIGUE, duration, 0));
            }
        }

        if (knockback > 0.0F) {
            Vector3d push = target.getPositionVec().subtract(attacker.getPositionVec());
            target.applyKnockback(knockback, -push.x, -push.z);
        }
        return new StrikeResult(true, total, stagger >= 0.4D);
    }

    /** Whether a block sits between the two entities. */
    public static boolean hasLineOfSight(World world, net.minecraft.entity.Entity from, net.minecraft.entity.Entity to) {
        Vector3d start = from.getPositionVec().add(0.0D, from.getEyeHeight(), 0.0D);
        Vector3d end = to.getPositionVec().add(0.0D, to.getEyeHeight() * 0.5D, 0.0D);
        RayTraceResult hit = world.rayTraceBlocks(new RayTraceContext(start, end,
            RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, from));
        return hit.getType() == RayTraceResult.Type.MISS;
    }

    /** Result of a damage application. */
    public static final class StrikeResult {
        public final boolean applied;
        public final float finalDamage;
        public final boolean staggered;

        public StrikeResult(boolean applied, float finalDamage, boolean staggered) {
            this.applied = applied;
            this.finalDamage = finalDamage;
            this.staggered = staggered;
        }
    }
}
