package dev.almuddaththir.mex.enchantment;

import dev.almuddaththir.mex.item.MexSpearItem;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;

/**
 * Piercing: a thrust that finds the gap in armour.
 *
 * <p>Each level adds 6% armour penetration on top of the weapon's own, capped at 85% total.
 * It is the only MEX enchantment that is flat-out offensive against armoured targets, which
 * is why it is limited to three levels and slightly expensive.</p>
 */
public final class MexPiercingEnchantment extends MexCombatEnchantment {
    public MexPiercingEnchantment() {
        super(Rarity.UNCOMMON, 3, 14, 9, 20);
    }

    @Override
    protected boolean acceptsWeapon(ItemStack stack) {
        // Thrusting weapons only: a mace does not "pierce".
        return stack.getItem() instanceof MexSpearItem
            || (stack.getItem() instanceof dev.almuddaththir.mex.item.MexMeleeWeaponItem
                && isThrusting(((dev.almuddaththir.mex.item.MexMeleeWeaponItem) stack.getItem())
                    .getFamily()));
    }

    private static boolean isThrusting(dev.almuddaththir.mex.weapon.WeaponFamily family) {
        switch (family) {
            case SPEAR:
            case RAPIER:
            case WAR_PICK:
            case JAVELIN:
            case DAGGER:
                return true;
            default:
                return false;
        }
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return acceptsWeapon(stack);
    }
}
