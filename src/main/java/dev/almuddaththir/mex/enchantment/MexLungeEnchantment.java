package dev.almuddaththir.mex.enchantment;

import dev.almuddaththir.mex.item.MexSpearItem;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentType;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;

/**
 * Propels the wielder during a charged MEX spear thrust.
 * The movement is applied by the weapon on the logical server.
 */
public final class MexLungeEnchantment extends Enchantment {
    public MexLungeEnchantment() {
        super(Rarity.RARE, EnchantmentType.WEAPON,
            new EquipmentSlotType[] { EquipmentSlotType.MAINHAND, EquipmentSlotType.OFFHAND });
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinEnchantability(int level) {
        return 12 + (level - 1) * 14;
    }

    @Override
    public int getMaxEnchantability(int level) {
        return getMinEnchantability(level) + 18;
    }

    @Override
    public boolean canApply(ItemStack stack) {
        return stack.getItem() instanceof MexSpearItem;
    }

    @Override
    public boolean isTreasureEnchantment() {
        return false;
    }
}
