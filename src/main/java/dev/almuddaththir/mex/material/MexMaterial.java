package dev.almuddaththir.mex.material;

/**
 * The eleven MEX weapon material families, in progression order.
 *
 * <p>Values are tuned independently of vanilla {@code IItemTier} because MEX weapons
 * derive their stats from a {@link WeaponProfile} multiplied by material factors.</p>
 */
public enum MexMaterial {
    WOOD("wood", 1.00F, 0.85F, 0.65F, 0.75F, 0.55F, 0.55F, 0.0F, 0.0F),
    FLINT("flint", 1.05F, 0.95F, 0.70F, 0.80F, 0.60F, 0.65F, 0.02F, 0.0F),
    STONE("stone", 1.10F, 1.05F, 0.75F, 0.90F, 0.70F, 0.70F, 0.03F, 0.0F),
    COPPER("copper", 1.18F, 1.15F, 0.85F, 1.00F, 0.90F, 0.80F, 0.05F, 0.0F),
    BRONZE("bronze", 1.26F, 1.25F, 0.95F, 1.15F, 1.05F, 0.90F, 0.07F, 0.02F),
    IRON("iron", 1.30F, 1.30F, 1.00F, 1.25F, 1.10F, 0.95F, 0.08F, 0.03F),
    GOLD("gold", 1.10F, 1.10F, 1.75F, 1.40F, 0.65F, 1.30F, 0.04F, 0.0F),
    STEEL("steel", 1.42F, 1.42F, 1.50F, 1.30F, 1.30F, 1.00F, 0.14F, 0.07F),
    DIAMOND("diamond", 1.52F, 1.50F, 2.00F, 1.45F, 1.45F, 1.05F, 0.16F, 0.05F),
    NETHERITE("netherite", 1.62F, 1.60F, 2.10F, 1.55F, 1.55F, 1.05F, 0.22F, 0.08F),
    /** Placeholder for future MEX-only alloys; keeps the enum extensible for datapack tiers. */
    AETHER("aether", 1.80F, 1.70F, 2.40F, 1.65F, 1.75F, 1.10F, 0.28F, 0.12F);

    private final String id;
    private final float damage;
    private final float durability;
    private final float speed;
    private final float weight;
    private final float armorPen;
    private final float enchantability;
    private final float stagger;
    private final float critChance;

    MexMaterial(String id, float damage, float durability, float speed, float weight,
                float armorPen, float enchantability, float stagger, float critChance) {
        this.id = id;
        this.damage = damage;
        this.durability = durability;
        this.speed = speed;
        this.weight = weight;
        this.armorPen = armorPen;
        this.enchantability = enchantability;
        this.stagger = stagger;
        this.critChance = critChance;
    }

    public String getId() { return id; }
    public float getDamageFactor() { return damage; }
    public float getDurabilityFactor() { return durability; }
    public float getSpeedFactor() { return speed; }
    public float getWeightFactor() { return weight; }
    public float getArmorPenetration() { return armorPen; }
    public float getEnchantabilityFactor() { return enchantability; }
    public float getStaggerFactor() { return stagger; }
    public float getCritChance() { return critChance; }

    /** Base durability of a weapon head made from this material. */
    public float baseDurability() {
        return 220.0F * durability;
    }

    /**
     * Strict lookup: returns {@code null} for unknown ids. {@link #byId(String)} keeps its
     * legacy wood default for call sites that need a usable value.
     */
    public static MexMaterial byIdOrNull(String id) {
        if (id == null) {
            return null;
        }
        for (MexMaterial material : values()) {
            if (material.id.equals(id)) {
                return material;
            }
        }
        return null;
    }

    public static MexMaterial byId(String id) {
        for (MexMaterial material : values()) {
            if (material.id.equals(id)) {
                return material;
            }
        }
        return WOOD;
    }

    public static MexMaterial byOrdinal(int ordinal) {
        MexMaterial[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return WOOD;
        }
        return values[ordinal];
    }
}
