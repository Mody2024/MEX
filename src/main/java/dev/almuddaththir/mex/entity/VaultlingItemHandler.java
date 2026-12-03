package dev.almuddaththir.mex.entity;

import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

/**
 * Item-handler capability for the Vaultling, so hoppers, pipes and other mods can automate
 * it. Every insertion respects slot filters, protected items, per-slot capacity and the
 * same merge order the manual GUI uses, which keeps automation and the player from ever
 * double-counting a stack.
 */
public final class VaultlingItemHandler implements IItemHandler {
    private final VaultlingEntity vaultling;

    public VaultlingItemHandler(VaultlingEntity vaultling) {
        this.vaultling = vaultling;
    }

    @Override
    public int getSlots() {
        return vaultling.getSlotCount();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return vaultling.getSlotStack(slot);
    }

    /** Extraction is allowed only for the owner-driven GUI path; automation may withdraw. */
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = vaultling.getSlotStack(slot);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = stack.copy();
        out.setCount(Math.min(amount, stack.getCount()));
        if (!simulate) {
            vaultling.shrinkSlot(slot, out.getCount());
        }
        return out;
    }

    @Override
    public int getSlotLimit(int slot) {
        return vaultling.getCapacityPerSlot();
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return vaultling.acceptsInSlot(slot, stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !vaultling.acceptsInSlot(slot, stack)) {
            return stack;
        }
        ItemStack left = vaultling.insertIntoSlot(slot, stack, simulate);
        return left;
    }
}
