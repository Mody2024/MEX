package dev.almuddaththir.mex.item;

import java.util.function.Supplier;
import net.minecraft.util.LazyValue;
import net.minecraft.item.IItemTier;
import net.minecraft.item.crafting.Ingredient;
import dev.almuddaththir.mex.registry.MexItems;
import net.minecraft.item.Items;

public enum MexItemTier implements IItemTier {
    WOOD(59, 2.0F, 0.0F, 0, 15, () -> Ingredient.fromItems(Items.OAK_PLANKS)),
    FLINT(90, 2.5F, 0.5F, 1, 5, () -> Ingredient.fromItems(Items.FLINT)),
    STONE(131, 4.0F, 1.0F, 1, 5, () -> Ingredient.fromItems(Items.COBBLESTONE)),
    COPPER(180, 5.0F, 1.5F, 2, 12, () -> Ingredient.fromItems(MexItems.COPPER_INGOT.get())),
    BRONZE(240, 6.0F, 2.0F, 2, 16, () -> Ingredient.fromItems(MexItems.BRONZE_INGOT.get())),
    IRON(250, 6.0F, 2.0F, 2, 14, () -> Ingredient.fromItems(Items.IRON_INGOT)),
    GOLD(32, 12.0F, 0.0F, 0, 22, () -> Ingredient.fromItems(Items.GOLD_INGOT)),
    STEEL(420, 7.0F, 2.5F, 3, 18, () -> Ingredient.fromItems(MexItems.STEEL_INGOT.get())),
    DIAMOND(1561, 8.0F, 3.0F, 3, 10, () -> Ingredient.fromItems(Items.DIAMOND)),
    NETHERITE(2031, 9.0F, 4.0F, 4, 15, () -> Ingredient.fromItems(Items.NETHERITE_INGOT));
    private final int uses; private final float speed; private final float attackDamage;
    private final int harvestLevel; private final int enchantability; private final LazyValue<Ingredient> repair;
    MexItemTier(int uses, float speed, float attackDamage, int harvestLevel, int enchantability, Supplier<Ingredient> repair) {
        this.uses = uses; this.speed = speed; this.attackDamage = attackDamage;
        this.harvestLevel = harvestLevel; this.enchantability = enchantability; this.repair = new LazyValue<>(repair);
    }
    @Override public int getMaxUses() { return uses; }
    @Override public float getEfficiency() { return speed; }
    @Override public float getAttackDamage() { return attackDamage; }
    @Override public int getHarvestLevel() { return harvestLevel; }
    @Override public int getEnchantability() { return enchantability; }
    @Override public Ingredient getRepairMaterial() { return repair.getValue(); }

    /** Maps a MEX material to its vanilla-style tool tier (used by legendary weapons). */
    public static MexItemTier forMaterial(dev.almuddaththir.mex.material.MexMaterial material) {
        switch (material) {
            case WOOD: return WOOD;
            case FLINT: return FLINT;
            case STONE: return STONE;
            case COPPER: return COPPER;
            case BRONZE: return BRONZE;
            case GOLD: return GOLD;
            case STEEL: return STEEL;
            case DIAMOND: return DIAMOND;
            case NETHERITE: return NETHERITE;
            case IRON:
            default: return IRON;
        }
    }
}
