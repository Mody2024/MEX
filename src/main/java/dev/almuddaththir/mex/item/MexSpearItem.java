package dev.almuddaththir.mex.item;

import net.minecraft.item.ItemGroup;
import net.minecraft.item.SwordItem;

public final class MexSpearItem extends SwordItem {
    public MexSpearItem(MexItemTier tier, int attackDamage, float attackSpeed) {
        super(tier, attackDamage, attackSpeed, new Properties().group(ItemGroup.COMBAT).maxStackSize(1));
    }
}
