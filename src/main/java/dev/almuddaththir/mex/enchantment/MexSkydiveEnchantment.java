package dev.almuddaththir.mex.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;

/**
 * Skydive: turns an elytra dive into a spear thrust.
 *
 * <p>Without it an elytra strike still gets the base dive bonus; each level adds a little
 * multiplier and flat damage, up to 1.9x / +7 damage. Three levels, rare, and excluded with
 * Lunge so the two movement mechanics cannot be stacked into a single absurd leap.</p>
 */
public final class MexSkydiveEnchantment extends MexCombatEnchantment {
    public MexSkydiveEnchantment() {
        super(Rarity.RARE, 3, 20, 12, 26);
    }

    @Override
    protected boolean acceptsWeapon(ItemStack stack) {
        return isSpearFamily(stack);
    }

    @Override
    protected boolean canApplyTogether(Enchantment other) {
        return super.canApplyTogether(other)
            && other != dev.almuddaththir.mex.registry.MexEnchantments.LUNGE.get();
    }

    @Override
    public boolean isTreasureEnchantment() {
        return false;
    }

    @Override
    public boolean canGenerateInLoot() {
        return true;
    }
}
