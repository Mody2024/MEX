package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.machine.TileMachineBase;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/**
 * Adapter that lets container {@link net.minecraft.inventory.container.Slot}s read and
 * write the machine's real inventory (so automation and the GUI share one source of truth).
 */
public class MachineInventoryWrapper implements IInventory {
    private final TileMachineBase machine;
    private final NonNullList<ItemStack> items;

    public MachineInventoryWrapper(TileMachineBase machine) {
        this.machine = machine;
        this.items = machine.getItems();
    }

    @Override
    public int getSizeInventory() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return index >= 0 && index < items.size() ? items.get(index) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        ItemStack stack = net.minecraft.inventory.ItemStackHelper.getAndSplit(items, index, count);
        if (!stack.isEmpty()) {
            markDirty();
        }
        return stack;
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        ItemStack stack = net.minecraft.inventory.ItemStackHelper.getAndRemove(items, index);
        if (!stack.isEmpty()) {
            markDirty();
        }
        return stack;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        items.set(index, stack);
        markDirty();
    }

    @Override
    public void markDirty() {
        machine.markDirty();
    }

    @Override
    public boolean isUsableByPlayer(PlayerEntity player) {
        return true;
    }

    @Override
    public void openInventory(PlayerEntity player) {
    }

    @Override
    public void closeInventory(PlayerEntity player) {
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return machine.canInsertIntoSlot(index, stack);
    }

    @Override
    public void clear() {
        items.clear();
    }
}
