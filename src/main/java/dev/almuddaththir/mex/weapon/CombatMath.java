package dev.almuddaththir.mex.weapon;

/**
 * The damage maths of a MEX strike, kept free of Minecraft types so CI can execute it.
 *
 * <p>MEX resolves its own melee hits (the vanilla hit is cancelled) precisely so it can apply
 * armour penetration and per-family behaviour. The cost of that is that <em>every</em> vanilla
 * combat enchantment has to be applied here by hand; this class is the single place that
 * decides how much each one is worth, and {@code tools/logic_check} asserts the resulting
 * numbers, so an enchantment cannot silently become a no-op again.</p>
 */
public final class CombatMath {
    private CombatMath() {
    }

    /** Maximum charged-window ticks. Shared with the items so the two cannot drift apart. */
    public static final int MIN_CHARGE_TICKS = 5;
    public static final int MAX_CHARGE_TICKS = 22;

    /** Damage multiplier of the charge window: 0.72 at a tap, 1.20 at full charge. */
    public static double chargeFactor(float charge) {
        float clamped = clamp(charge, 0.0F, 1.0F);
        return 0.72D + 0.48D * clamped;
    }

    /** Normalised charge from the ticks the use key was held. */
    public static float chargeFromTicks(int ticks) {
        int usable = ticks - MIN_CHARGE_TICKS;
        if (usable <= 0) {
            return 0.0F;
        }
        return clamp(usable / (float) (MAX_CHARGE_TICKS - MIN_CHARGE_TICKS), 0.0F, 1.0F);
    }

    /**
     * Vanilla Sharpness / Smite / Bane of Arthropods damage.
     *
     * <p>These mirror {@code EnchantmentHelper.getModifierForCreature}: Sharpness adds
     * {@code 0.5 * level + 0.5} to every target, Smite adds {@code 2.5 * level} to undead and
     * Bane adds {@code 2.5 * level} to arthropods. Only the matching one applies per target,
     * which is the vanilla rule this class exists to preserve.</p>
     */
    public static float enchantmentDamageBonus(int sharpness, int smite, int bane,
                                               boolean undead, boolean arthropod) {
        float bonus = sharpness <= 0 ? 0.0F : 0.5F * sharpness + 0.5F;
        if (undead && smite > 0) {
            bonus += 2.5F * smite;
        }
        if (arthropod && bane > 0) {
            bonus += 2.5F * bane;
        }
        return bonus;
    }

    /**
     * Knockback enchantment adds half a block of push per level, on top of the family's own
     * weight-driven knockback (vanilla: {@code level * 0.5}).
     */
    public static float knockbackFromLevel(int knockbackLevel) {
        return knockbackLevel <= 0 ? 0.0F : knockbackLevel * 0.5F;
    }

    /** Fire Aspect burns for four seconds per level, like vanilla. */
    public static int fireAspectSeconds(int fireAspectLevel) {
        return Math.max(0, fireAspectLevel) * 4;
    }

    /**
     * Sweep the arc used by a charged thrust. Wider weapons legitimately sweep more, but the
     * hard cap keeps a full charge from becoming an area attack.
     */
    public static double arcDegrees(float familyKnockback) {
        return Math.min(62.0D, 28.0D + familyKnockback * 18.0D);
    }

    /** Reach of a swing at a given charge. The cap stops a thrust reaching across a room. */
    public static double reachFor(double familyReach, float charge) {
        double reach = familyReach + clamp(charge, 0.0F, 1.0F) * 0.55D;
        return Math.min(6.5D, reach);
    }

    /**
     * Sprint bonus: a real momentum reward that saturates. The old formula multiplied raw
     * horizontal speed by 11 with no ceiling, which let a jumping sprint crit for absurd
     * numbers.
     */
    public static double sprintBonus(double horizontalSpeed) {
        double speed = clamp(speed2d(horizontalSpeed, 0.0D), 0.0D, 0.42D);
        return speed * 11.0D;
    }

    /**
     * Momentum enchantment: converts sustained movement into damage, and pays extra when the
     * strike lands at full charge (a "well-timed" hit). Standing still gives nothing.
     *
     * @param horizontalSpeed player horizontal speed in blocks/tick
     * @param charge          the strike's charge, 0..1
     */
    public static double momentumBonus(double horizontalSpeed, int level, float charge) {
        if (level <= 0 || horizontalSpeed <= 0.02D) {
            return 0.0D;
        }
        double speedFactor = Math.min(1.0D, horizontalSpeed / 0.30D);
        double timing = charge >= 0.85F ? 1.0D : 0.45D + 0.4D * charge;
        return 0.9D * level * speedFactor * timing;
    }

    /**
     * Counter enchantment: rewards a strike that lands just after the player was hit, turning
     * the charge window into a defensive tool. {@code ticksSinceHurt} is the age of the last
     * damage taken.
     */
    public static double counterBonus(int ticksSinceHurt, int level, float charge) {
        if (level <= 0 || ticksSinceHurt <= 0 || ticksSinceHurt > 60) {
            return 0.0D;
        }
        // Freshness: full value immediately after being hit, decaying over three seconds.
        double freshness = 1.0D - (ticksSinceHurt / 60.0D);
        return 1.25D * level * freshness * (0.6D + 0.4D * clamp(charge, 0.0F, 1.0F));
    }

    /**
     * Tidal enchantment: a spear is the obvious weapon to fight from water with, so this adds
     * damage while the wielder stands in water (full) or in rain (half). It never applies on
     * dry land, so it is a real situational trade rather than a flat buff.
     */
    public static double tidalBonus(int level, boolean inWater, boolean inRain) {
        if (level <= 0) {
            return 0.0D;
        }
        double scale = inWater ? 1.0D : (inRain ? 0.5D : 0.0D);
        return 1.1D * level * scale;
    }

    /**
     * Armour penetration: Piercing levels ignore part of the target's armour, added on top of
     * the weapon's own penetration. Capped so armour can never be fully ignored.
     */
    public static double armorPenetration(double weaponPen, int piercingLevel) {
        double total = weaponPen + 0.06D * Math.max(0, piercingLevel);
        return Math.min(0.85D, total);
    }

    /**
     * The elytra thrust: a dive-strike that scales with how fast the player is actually flying
     * and how steep the dive is.
     *
     * <p>Design limits, all enforced here so the item cannot accidentally exceed them:</p>
     * <ul>
     *   <li>no speed, no bonus: hovering with an elytra is not a dive.</li>
     *   <li>the multiplier saturates at 1.9× so a rocket-boosted dive cannot one-shot anything;</li>
     *   <li>the absolute bonus is capped at {@link #ELYTRA_MAX_BONUS} damage;</li>
     *   <li>the caller applies a cooldown, so this cannot be chained faster than the weapon's
     *       own swing speed.</li>
     * </ul>
     *
     * @param speed     horizontal flight speed in blocks/tick
     * @param diveRate  downward speed (positive = descending) in blocks/tick
     * @param level     elytra-related enchant level (0 = plain elytra strike, still allowed)
     * @param charge    the strike's charge, 0..1
     */
    public static double elytraMultiplier(double speed, double diveRate, int level, float charge) {
        if (!isElytraWorthBonus(speed, diveRate)) {
            return 1.0D;
        }
        double dive = clamp(diveRate / 1.2D, 0.0D, 1.0D);
        double multiplier = 1.0D + 0.45D * dive + 0.18D * Math.min(1.0D, speed / 1.2D)
            + 0.06D * Math.max(0, level);
        double chargeFactor = 1.0D + 0.12D * clamp(charge, 0.0F, 1.0F);
        return Math.min(1.9D, multiplier * chargeFactor);
    }

    /** Extra flat damage of an elytra dive, on top of the multiplier, capped. */
    public static double elytraFlatBonus(double speed, double diveRate, int level, float charge) {
        if (!isElytraWorthBonus(speed, diveRate)) {
            return 0.0D;
        }
        double dive = clamp(diveRate / 1.2D, 0.0D, 1.0D);
        double bonus = (1.6D * dive + 0.8D * Math.min(1.0D, speed / 1.2D)) * (0.7D + 0.3D * charge)
            + 0.5D * Math.max(0, level);
        return Math.min(ELYTRA_MAX_BONUS, bonus);
    }

    /**
     * An elytra strike counts only if the player is genuinely flying forward: some horizontal
     * speed and either descending or moving fast enough. Merely being airborne is not enough.
     */
    public static boolean isElytraWorthBonus(double speed, double diveRate) {
        return speed >= ELYTRA_MIN_SPEED && (diveRate >= ELYTRA_MIN_DIVE || speed >= 0.55D);
    }

    public static final double ELYTRA_MIN_SPEED = 0.30D;
    public static final double ELYTRA_MIN_DIVE = 0.08D;
    public static final double ELYTRA_MAX_BONUS = 7.0D;
    /** Ticks of attack cooldown after an elytra strike; stops dive-strike spam. */
    public static final int ELYTRA_COOLDOWN_TICKS = 30;

    /** Cooldown in ticks for a family+material swing, damped so fast materials stay sane. */
    public static int cooldownTicks(int familyCooldown, float materialSpeedFactor) {
        double damped = 0.75D + 0.25D * clamp(materialSpeedFactor, 0.5F, 2.5F);
        int ticks = (int) Math.round(familyCooldown / damped);
        return Math.max(4, Math.min(60, ticks));
    }

    /** Cooldown floor while the attack indicator has not recovered. */
    public static int hitCooldownFor(int baseCooldown) {
        return Math.max(4, Math.min(baseCooldown, 20));
    }

    private static double speed2d(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }
}
