package dev.almuddaththir.mex.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;

/**
 * Counter: the disciplined answer to being hit.
 *
 * <p>Landing a strike within three seconds of taking damage adds {@code 1.25 * level} damage,
 * decaying with the age of the wound and fully paid only at high charge. Two levels, and it
 * does not stack with Momentum — the two would otherwise reward running away <em>and</em>
 * standing your ground for the same hit.</p>
 */
public final class MexCounterEnchantment extends MexCombatEnchantment {
    public MexCounterEnchantment() {
        super(Rarity.RARE, 2, 18, 16, 24);
    }

    @Override
    protected boolean acceptsWeapon(ItemStack stack) {
        // A defensive reply is a real fighting weapon's job; thrown blades are not it.
        return stack.getItem() instanceof dev.almuddaththir.mex.item.MexMeleeWeaponItem
            && !((dev.almuddaththir.mex.item.MexMeleeWeaponItem) stack.getItem())
                .getFamily().isThrown();
    }

    @Override
    protected boolean canApplyTogether(Enchantment other) {
        return super.canApplyTogether(other)
            && other != dev.almuddaththir.mex.registry.MexEnchantments.MOMENTUM.get();
    }

    @Override
    public boolean isTreasureEnchantment() {
        return false;
    }

    @Override
    public boolean canVillagerTrade() {
        return true;
    }
}
