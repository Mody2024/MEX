package dev.almuddaththir.mex.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;

/**
 * Tidal: the weapon is homes in water, and so is its wielder.
 *
 * <p>Adds damage while standing in water, half of that in rain, nothing on dry land. Three
 * levels at 1.1 damage each, so a Tidal III spear hits for +3.3 in water — enough to matter
 * in an ocean monument, useless in a desert. It fits spears and polearms, not blunt weapons,
 * and is excluded with Impaling-style flat damage so it cannot double-dip with Sharpness at
 * full strength.</p>
 */
public final class MexTidalEnchantment extends MexCombatEnchantment {
    public MexTidalEnchantment() {
        super(Rarity.UNCOMMON, 3, 13, 8, 18);
    }

    @Override
    protected boolean acceptsWeapon(ItemStack stack) {
        return isSpearFamily(stack) || (stack.getItem()
            instanceof dev.almuddaththir.mex.item.MexMeleeWeaponItem
            && ((dev.almuddaththir.mex.item.MexMeleeWeaponItem) stack.getItem())
                .getFamily().getReach() >= 2.9D);
    }

    @Override
    protected boolean canApplyTogether(Enchantment other) {
        // Tidal answers "am I wet", Sharpness answers "how hard do I hit": no stacking.
        return super.canApplyTogether(other) && other != net.minecraft.enchantment.Enchantments.SHARPNESS;
    }

    @Override
    public boolean isTreasureEnchantment() {
        return false;
    }
}
