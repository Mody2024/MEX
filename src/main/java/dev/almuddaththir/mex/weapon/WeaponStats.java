package dev.almuddaththir.mex.weapon;

import dev.almuddaththir.mex.material.MexMaterial;
import net.minecraft.util.math.MathHelper;

/**
 * Aggregated stat block for a weapon family built from a material.
 *
 * <p>Stats are computed rather than hardcoded so that the Assembly Station can
 * recompute them live as the player swaps parts.</p>
 */
public final class WeaponStats {
    public final double attackDamage;
    public final double attackSpeed;
    public final double reach;
    public final double weight;
    public final double armorPenetration;
    public final double stagger;
    public final double critChance;
    public final int maxDurability;
    public final double enchantability;
    public final int cooldownTicks;
    public final double exhaustion;

    public WeaponStats(double attackDamage, double attackSpeed, double reach, double weight,
                       double armorPenetration, double stagger, double critChance,
                       int maxDurability, double enchantability, int cooldownTicks, double exhaustion) {
        this.attackDamage = round2(attackDamage);
        this.attackSpeed = round2(attackSpeed);
        this.reach = round2(reach);
        this.weight = round2(weight);
        this.armorPenetration = round2(armorPenetration);
        this.stagger = round2(stagger);
        this.critChance = round2(critChance);
        this.maxDurability = maxDurability;
        this.enchantability = round2(enchantability);
        this.cooldownTicks = cooldownTicks;
        this.exhaustion = round2(exhaustion);
    }

    /**
     * Computes stats for a family built from a material.
     *
     * @param partQuality multiplicative quality from assembled parts (1.0 is neutral)
     */
    public static WeaponStats compute(WeaponFamily family, MexMaterial material, float partQuality) {
        double damage = family.getBaseDamage() * material.getDamageFactor() * partQuality;
        // Vanilla attack speed = 4.0 + modifier, so the modifier is (speed - 4).
        // The attribute modifier stays family-driven: multiplying it by a material factor
        // made steel and gold halberds swing faster than daggers, because a heavy family
        // still has a large modifier. Material speed now shows up where it belongs, in the
        // swing cooldown below.
        double attackSpeed = family.getAttackSpeedModifier();
        double reach = family.getReach() + (material == MexMaterial.WOOD ? -0.05D : 0.0D);
        double weight = family.getWeightBase() * material.getWeightFactor();
        double armorPen = Math.min(0.95D, family.getArmorPenetration() * 0.6D + material.getArmorPenetration());
        double stagger = 0.1D * family.getWeightBase() + material.getStaggerFactor();
        double crit = Math.min(0.6D, 0.05D + material.getCritChance() + (family == WeaponFamily.DAGGER ? 0.12D : 0.0D));
        int durability = Math.max(12, (int) (material.baseDurability()
            * (0.75D + weight * 0.25D) * partQuality));
        double enchantability = 6.0D + 14.0D * material.getEnchantabilityFactor();
        // The family's cooldown is the authority on how often a weapon may swing; material
        // speed scales it mildly and monotonically. Deriving the cooldown from the family
        // attack-speed modifier instead let heavy steel/gold weapons swing faster than daggers.
        double speedScalar = 0.75D + 0.25D
            * MathHelper.clamp(material.getSpeedFactor(), 0.5D, 2.6D);
        int cooldown = Math.max(3, (int) Math.round(family.getCooldownTicks() / speedScalar));
        double exhaustion = family.getExhaustionCost() * weight / speedScalar;
        return new WeaponStats(damage, attackSpeed, reach, weight, armorPen, stagger, crit,
            durability, enchantability, cooldown, exhaustion);
    }

    /** The vanilla equipment attribute modifier for attack speed is (speed - 4). */
    public double attackSpeedModifier() {
        return attackSpeed - 4.0D;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }
}
