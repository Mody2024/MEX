package dev.almuddaththir.mex.weapon;

import dev.almuddaththir.mex.material.MexMaterial;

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
        double attackSpeed = family.getAttackSpeedModifier() * material.getSpeedFactor();
        double reach = family.getReach() + (material == MexMaterial.WOOD ? -0.05D : 0.0D);
        double weight = family.getWeightBase() * material.getWeightFactor();
        // Armour penetration blends the family's piercing shape with the material's edge.
        // The old additive form saturated at the 0.95 cap for everything above wood, which
        // made the stat meaningless; this keeps a real spread from ~5% to ~75%.
        double armorPen = Math.min(0.75D, 0.05D
            + 0.35D * clamp01((family.getArmorPenetration() - 0.55F) / 1.30F)
            + 0.35D * clamp01((material.getArmorPenetration() - 0.55F) / 1.20F));
        double stagger = 0.1D * family.getWeightBase() + material.getStaggerFactor();
        double crit = Math.min(0.6D, 0.05D + material.getCritChance() + (family == WeaponFamily.DAGGER ? 0.12D : 0.0D));
        int durability = Math.max(12, (int) (material.baseDurability()
            * (0.75D + weight * 0.25D) * partQuality));
        double enchantability = 6.0D + 14.0D * material.getEnchantabilityFactor();
        int cooldown = Math.max(3, (int) Math.round(family.getCooldownTicks() * (1.35D - 0.45D * attackSpeed)));
        double exhaustion = family.getExhaustionCost() * weight;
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

    private static double clamp01(double value) {
        return value < 0.0D ? 0.0D : (value > 1.0D ? 1.0D : value);
    }
}
