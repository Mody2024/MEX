package dev.almuddaththir.mex.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;

/**
 * Momentum: a strike thrown while moving hits harder, and a fully charged strike hits
 * hardest of all.
 *
 * <p>Two levels, capped: the bonus is {@code 0.9 * level} at full running speed and full
 * charge, which is worth about one extra material tier and stops there. It does not apply to
 * a standing player, so it is a mobility reward rather than a flat buff, and it is excluded
 * with Lunge (that would be free speed <em>and</em> free damage off one mechanic).</p>
 */
public final class MexMomentumEnchantment extends MexCombatEnchantment {
    public MexMomentumEnchantment() {
        super(Rarity.UNCOMMON, 2, 16, 14, 22);
    }

    @Override
    protected boolean canApplyTogether(Enchantment other) {
        return super.canApplyTogether(other) && other != dev.almuddaththir.mex.registry.MexEnchantments.LUNGE.get()
            && !excludesDamageEnchantments(other);
    }

    @Override
    public boolean isTreasureEnchantment() {
        return false;
    }

    @Override
    public boolean canVillagerTrade() {
        return true;
    }

    @Override
    public boolean canGenerateInLoot() {
        return true;
    }
}
