package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import javax.annotation.Nullable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

/**
 * A vault slot: a normal slot plus the Vaultling's own rules.
 *
 * <p>It adds the vault's per-slot capacity to the stack limit. Without this the grid fell
 * back to vanilla's limit of 64, which is above the vault's capacity, so the container let
 * the player place a 64-stack in a slot the entity only accepts 9-36 of — and the overload
 * was silently truncated on the next write, deleting items. It also keeps filter, protection
 * and pod-size checks in one place instead of an anonymous subclass.</p>
 */
public class VaultSlot extends Slot {
    @Nullable
    private final VaultlingEntity vaultling;

    public VaultSlot(IInventory vaultInventory, int vaultIndex, int xPosition, int yPosition,
                     @Nullable VaultlingEntity vaultling) {
        super(vaultInventory, vaultIndex, xPosition, yPosition);
        this.vaultling = vaultling;
    }

    @Override
    public int getSlotStackLimit() {
        if (vaultling == null) {
            return inventory.getInventoryStackLimit();
        }
        return Math.min(inventory.getInventoryStackLimit(), vaultling.getCapacityPerSlot());
    }

    @Override
    public int getItemStackLimit(ItemStack stack) {
        return Math.min(stack.getMaxStackSize(), getSlotStackLimit());
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return vaultling == null || vaultling.acceptsInSlot(getSlotIndex(), stack);
    }

    @Override
    public boolean canTakeStack(PlayerEntity player) {
        if (vaultling == null) {
            return true;
        }
        ItemStack current = getStack();
        // Protected items stay put even through shift-click.
        return current.isEmpty() || !vaultling.isProtected(current);
    }

    /**
     * The grid always has 36 slots but the vault only grows to 36 as the pod is upgraded, so
     * slots past the current size are disabled rather than acting on a stack that is not there.
     */
    @Override
    public boolean isEnabled() {
        return getSlotIndex() < inventory.getSizeInventory();
    }
}
