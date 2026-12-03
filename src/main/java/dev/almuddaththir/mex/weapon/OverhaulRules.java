package dev.almuddaththir.mex.weapon;

import dev.almuddaththir.mex.material.MexMaterial;

/**
 * The rules of a weapon overhaul, with no Minecraft types so they can be tested directly.
 *
 * <p>{@link WeaponUpgrade} performs the item swap that applies these rules; this class decides
 * whether one is allowed at all. Keeping the decision here means CI can prove that a re-forge
 * can only ever move a weapon upwards and only a limited number of times.</p>
 */
public final class OverhaulRules {
    /** How many times one weapon may be re-forged. */
    public static final int MAX_LEVEL = 3;

    /**
     * Tier order an overhaul may follow, weakest first.
     *
     * <p>Gold is deliberately absent: it is a side-grade (fast and fragile), not a tier
     * above iron, and letting a re-forge move a weapon onto it would be a downgrade that
     * looked like an upgrade.</p>
     */
    private static final MexMaterial[] ORDER = {
        MexMaterial.WOOD, MexMaterial.FLINT, MexMaterial.STONE, MexMaterial.COPPER,
        MexMaterial.BRONZE, MexMaterial.IRON, MexMaterial.STEEL, MexMaterial.DIAMOND,
        MexMaterial.NETHERITE
    };

    private OverhaulRules() {
    }

    /** Position in the overhaul order, or -1 when a material has no tier (AETHER). */
    public static int rank(MexMaterial material) {
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] == material) {
                return i;
            }
        }
        return -1;
    }

    /** True when {@code target} is strictly above {@code current}. */
    public static boolean isUpgrade(MexMaterial current, MexMaterial target) {
        int from = rank(current);
        int to = rank(target);
        return from >= 0 && to >= 0 && to > from;
    }

    /**
     * Level a re-forge would produce. Reading the old level, adding one and writing it back
     * is what a save/load of the furnace output must reproduce, so it is modelled here.
     */
    public static int nextLevel(int level) {
        int current = clampLevel(level);
        return current >= MAX_LEVEL ? MAX_LEVEL : current + 1;
    }

    public static int clampLevel(int level) {
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }

    /** True when the weapon may still be re-forged. */
    public static boolean allowsLevel(int level) {
        return level >= 0 && level < MAX_LEVEL;
    }

    public static int size() {
        return ORDER.length;
    }

    public static MexMaterial at(int index) {
        return index >= 0 && index < ORDER.length ? ORDER[index] : MexMaterial.IRON;
    }
}
