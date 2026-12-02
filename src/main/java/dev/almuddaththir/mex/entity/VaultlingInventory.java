package dev.almuddaththir.mex.entity;

import javax.annotation.Nullable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/**
 * Live {@link IInventory} view over a Vaultling's storage.
 *
 * <p>The container used to own a shadow copy of the vault and push it back on close. Any
 * insert that happened while the GUI was open (pickup, station deposit, automation) was
 * silently overwritten on close, and the copy could also be written twice. This view reads
 * and writes the entity's list directly so there is exactly one owner of the items.</p>
 */
public final class VaultlingInventory implements IInventory {
    private final VaultlingEntity vaultling;

    public VaultlingInventory(VaultlingEntity vaultling) {
        this.vaultling = vaultling;
    }

    private NonNullList<ItemStack> items() {
        return vaultling.getInventory();
    }

    @Override
    public int getSizeInventory() {
        return items().size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items()) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        NonNullList<ItemStack> items = items();
        return index >= 0 && index < items.size() ? items.get(index) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        NonNullList<ItemStack> items = items();
        if (index < 0 || index >= items.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = net.minecraft.inventory.ItemStackHelper.getAndSplit(items, index, count);
        if (!stack.isEmpty()) {
            vaultling.onVaultContentsChanged();
        }
        return stack;
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        NonNullList<ItemStack> items = items();
        if (index < 0 || index >= items.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = net.minecraft.inventory.ItemStackHelper.getAndRemove(items, index);
        if (!stack.isEmpty()) {
            vaultling.onVaultContentsChanged();
        }
        return stack;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        NonNullList<ItemStack> items = items();
        if (index < 0 || index >= items.size()) {
            return;
        }
        items.set(index, stack);
        if (!stack.isEmpty() && stack.getCount() > getInventoryStackLimit()) {
            stack.setCount(getInventoryStackLimit());
        }
        vaultling.onVaultContentsChanged();
    }

    @Override
    public int getInventoryStackLimit() {
        return vaultling.getCapacityPerSlot();
    }

    @Override
    public void markDirty() {
        vaultling.onVaultContentsChanged();
    }

    @Override
    public boolean isUsableByPlayer(PlayerEntity player) {
        return vaultling.isAlive() && vaultling.isOwner(player)
            && player.getDistanceSq(vaultling) <= 64.0D;
    }

    @Override
    public void openInventory(PlayerEntity player) {
    }

    @Override
    public void closeInventory(PlayerEntity player) {
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return vaultling.acceptsInSlot(index, stack);
    }

    @Override
    public void clear() {
        items().clear();
        vaultling.onVaultContentsChanged();
    }

    @Nullable
    public VaultlingEntity getVaultling() {
        return vaultling;
    }
}
