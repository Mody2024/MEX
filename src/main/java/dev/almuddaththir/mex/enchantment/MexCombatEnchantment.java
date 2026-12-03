package dev.almuddaththir.mex.enchantment;

import dev.almuddaththir.mex.item.MexMeleeWeaponItem;
import dev.almuddaththir.mex.item.MexSpearItem;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentType;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;

/**
 * Shared base for the MEX combat enchantments.
 *
 * <p>Every MEX enchantment states its own level range, cost curve, applicability and
 * exclusions. They are ordinary {@link Enchantment}s, so they work at an enchanting table,
 * in an anvil and on enchanted books with no special-casing.</p>
 */
public abstract class MexCombatEnchantment extends Enchantment {
    private final int maxLevel;
    private final int minCostBase;
    private final int minCostPerLevel;
    private final int costSpread;

    protected MexCombatEnchantment(Rarity rarity, int maxLevel, int minCostBase,
                                   int minCostPerLevel, int costSpread) {
        super(rarity, EnchantmentType.WEAPON,
            new EquipmentSlotType[] { EquipmentSlotType.MAINHAND, EquipmentSlotType.OFFHAND });
        this.maxLevel = maxLevel;
        this.minCostBase = minCostBase;
        this.minCostPerLevel = minCostPerLevel;
        this.costSpread = costSpread;
    }

    @Override
    public int getMaxLevel() {
        return maxLevel;
    }

    @Override
    public int getMinEnchantability(int level) {
        return minCostBase + (level - 1) * minCostPerLevel;
    }

    @Override
    public int getMaxEnchantability(int level) {
        return getMinEnchantability(level) + costSpread;
    }

    /** Only MEX weapons: vanilla swords are already covered by their own enchantments. */
    @Override
    public boolean canApply(ItemStack stack) {
        return stack.getItem() instanceof MexMeleeWeaponItem && acceptsWeapon(stack);
    }

    /** Hook for enchantments that only fit certain families. */
    protected boolean acceptsWeapon(ItemStack stack) {
        return true;
    }

    protected static boolean isSpearFamily(ItemStack stack) {
        return stack.getItem() instanceof MexSpearItem
            || (stack.getItem() instanceof MexMeleeWeaponItem
                && ((MexMeleeWeaponItem) stack.getItem()).getFamily().isPolearm());
    }

    /**
     * Sharpness/Smite/Bane are mutually exclusive in vanilla and MEX keeps that: a weapon
     * cannot stack flat damage bonuses or double-count against one target.
     */
    protected boolean excludesDamageEnchantments(Enchantment other) {
        return other == Enchantments.SHARPNESS || other == Enchantments.SMITE
            || other == Enchantments.BANE_OF_ARTHROPODS;
    }

    @Override
    public boolean isTreasureEnchantment() {
        return false;
    }

    @Override
    public boolean isAllowedOnBooks() {
        return true;
    }
}
