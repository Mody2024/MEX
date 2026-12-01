package dev.almuddaththir.mex.weapon;

import java.util.Locale;

/**
 * The thirteen MEX weapon families. Each family has a distinct profile: reach,
 * damage, swing speed, weight, and an innate special behaviour implemented in
 * {@link dev.almuddaththir.mex.item.MexMeleeWeaponItem} or a dedicated subclass.
 */
public enum WeaponFamily {
    /** Long reach, thrust-focused, strong armor penetration. */
    SPEAR("spear", 12, 3.25D, 1.28F, 0.85F, 1.10F, 0.9F, 22, 0.35F),
    /** Short reach, very fast, backstab and high crit chance. */
    DAGGER("dagger", 5, 2.35D, 0.62F, 1.65F, 0.70F, 0.55F, 14, 0.10F),
    /** Medium reach, fast consecutive stabs with a precision lunge. */
    RAPIER("rapier", 7, 2.85D, 0.82F, 1.45F, 0.80F, 1.05F, 18, 0.20F),
    /** Long sweeping polearm with wide arc. */
    GLAIVE("glaive", 12, 3.10D, 1.10F, 0.82F, 1.20F, 1.15F, 24, 0.45F),
    /** Heavy polearm: top thrust plus a crushing over-swing. */
    HALBERD("halberd", 13, 3.20D, 1.42F, 0.72F, 1.40F, 1.25F, 26, 0.55F),
    /** Armor-shredding pick with a piercing spike. */
    WAR_PICK("war_pick", 8, 2.60D, 1.00F, 0.95F, 1.35F, 1.00F, 20, 0.40F),
    /** Wide cleaving axe-head for multi-target sweeps. */
    BATTLEAXE("battleaxe", 10, 2.75D, 1.55F, 0.66F, 1.55F, 1.20F, 24, 0.60F),
    /** Very long reach, very heavy, staggering arc. */
    GREATSWORD("greatsword", 11, 3.05D, 1.75F, 0.70F, 1.70F, 1.35F, 28, 0.60F),
    /** Flexible chain weapon with a flail spin attack. */
    FLAIL("flail", 9, 2.90D, 1.20F, 0.90F, 1.45F, 1.10F, 22, 0.50F),
    /** Blunt mace with heavy stagger and knockback. */
    MACE("mace", 8, 2.55D, 1.45F, 0.60F, 1.85F, 1.30F, 24, 0.55F),
    /** Returning thrown weapon. */
    BOOMERANG("boomerang", 6, 2.60D, 0.90F, 0.55F, 0.85F, 0.90F, 16, 0.25F),
    /** Charged thrown spear. */
    JAVELIN("javelin", 9, 3.00D, 1.15F, 0.70F, 1.20F, 0.95F, 18, 0.30F),
    /** Quick thrown blades, stackable. */
    THROWING_KNIFE("throwing_knife", 4, 2.20D, 0.55F, 0.50F, 0.60F, 0.80F, 12, 0.15F);

    private final String id;
    private final int baseDamage;
    private final double reach;
    private final float attackSpeedModifier;
    private final float weightBase;
    private final float armorPen;
    private final float knockback;
    private final int cooldownTicks;
    private final float exhaustionCost;

    WeaponFamily(String id, int baseDamage, double reach, float attackSpeedModifier,
                 float weightBase, float armorPen, float knockback, int cooldownTicks,
                 float exhaustionCost) {
        this.id = id;
        this.baseDamage = baseDamage;
        this.reach = reach;
        this.attackSpeedModifier = attackSpeedModifier;
        this.weightBase = weightBase;
        this.armorPen = armorPen;
        this.knockback = knockback;
        this.cooldownTicks = cooldownTicks;
        this.exhaustionCost = exhaustionCost;
    }

    public String getId() { return id; }
    public int getBaseDamage() { return baseDamage; }
    public double getReach() { return reach; }
    public float getAttackSpeedModifier() { return attackSpeedModifier; }
    public float getWeightBase() { return weightBase; }
    public float getArmorPenetration() { return armorPen; }
    public float getKnockback() { return knockback; }
    public int getCooldownTicks() { return cooldownTicks; }
    public float getExhaustionCost() { return exhaustionCost; }

    /** Thrown families use the ranged pipeline instead of a melee swing. */
    public boolean isThrown() {
        return this == BOOMERANG || this == JAVELIN || this == THROWING_KNIFE;
    }

    /** Polearms gain a forward burst when the lunge enchantment fires. */
    public boolean isPolearm() {
        return this == SPEAR || this == GLAIVE || this == HALBERD;
    }

    /** Two-handed families cannot be used alongside a shield. */
    public boolean isTwoHanded() {
        return this == GREATSWORD || this == HALBERD || this == BATTLEAXE || this == GLAIVE;
    }

    public String getTranslationKey() {
        return "weapon.mex." + id;
    }

    public static WeaponFamily byId(String id) {
        String lower = id == null ? "" : id.toLowerCase(Locale.ROOT);
        for (WeaponFamily family : values()) {
            if (family.id.equals(lower)) {
                return family;
            }
        }
        return SPEAR;
    }
}
