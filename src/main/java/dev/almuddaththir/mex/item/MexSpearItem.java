package dev.almuddaththir.mex.item;

import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import net.minecraft.item.IItemTier;

/**
 * Dedicated spear behaviour: a longer thrust window than generic melee weapons,
 * extra reach while charging, and a stronger forward lunge.
 */
public final class MexSpearItem extends MexMeleeWeaponItem {
    public MexSpearItem(IItemTier tier, WeaponFamily family, WeaponStats stats) {
        super(family, tier, stats);
    }

    @Override
    public int getUseDuration(net.minecraft.item.ItemStack stack) {
        return 72000;
    }

    @Override
    public net.minecraft.item.UseAction getUseAction(net.minecraft.item.ItemStack stack) {
        return net.minecraft.item.UseAction.SPEAR;
    }
}
