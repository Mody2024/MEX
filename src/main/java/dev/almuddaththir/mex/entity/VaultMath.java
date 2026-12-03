package dev.almuddaththir.mex.entity;

/**
 * Vaultling capacity arithmetic, kept free of Minecraft types so it can be executed by CI.
 *
 * <p>{@code VaultlingEntity} reads its capacity from these constants directly; the class
 * exists so the growth curve and the "never shrink" invariant are provable without a running
 * game, and so the GUI, the capability and the entity cannot disagree about how many slots a
 * pod level unlocks.</p>
 */
public final class VaultMath {
    public static final int BASE_SLOTS = 9;
    public static final int MAX_SLOTS = 36;
    public static final int BASE_CAPACITY = 9;
    public static final int MAX_POD_LEVEL = 3;

    private VaultMath() {
    }

    public static int clampLevel(int level) {
        return Math.max(0, Math.min(MAX_POD_LEVEL, level));
    }

    /** Slots for a pod level: 9, 18, 27, 36. */
    public static int slotCount(int level) {
        return Math.min(MAX_SLOTS, BASE_SLOTS + clampLevel(level) * 9);
    }

    /** Item capacity of each slot: 9 at level 0, +9 per pod level. */
    public static int capacityPerSlot(int level) {
        return BASE_CAPACITY + clampLevel(level) * 9;
    }

    /** Loaded slot count: an oversized old save must never lose its slots. */
    public static int loadSlotCount(int storedSlots, int podLevel) {
        int stored = Math.max(BASE_SLOTS, Math.min(MAX_SLOTS, storedSlots));
        return Math.max(stored, slotCount(podLevel));
    }

    /** Total item units the vault can hold at a pod level. */
    public static int totalCapacity(int level) {
        return slotCount(level) * capacityPerSlot(level);
    }
}
