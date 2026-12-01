package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.machine.TileMachineBase;
import javax.annotation.Nullable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.ContainerType;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

/**
 * Shared container layout for MEX machines: machine slots on top, the player
 * inventory and hotbar below, and the machine's {@code IIntArray} tracked so the
 * GUI can render progress and heat without extra packets.
 */
public abstract class MachineContainerBase extends Container {
    protected final IInventory machineInventory;
    @Nullable
    protected final TileMachineBase machine;

    protected MachineContainerBase(@Nullable ContainerType<?> type, int windowId,
                                   PlayerInventory playerInventory, IInventory inventory,
                                   @Nullable TileMachineBase machine) {
        super(type, windowId);
        this.machineInventory = inventory;
        this.machine = machine;
        if (machine != null) {
            this.trackIntArray(machine.fields);
        }
    }

    protected void addMachineSlot(int index, int x, int y) {
        this.addSlot(new Slot(machineInventory, index, x, y));
    }

    protected void addPlayerSlots(PlayerInventory playerInventory, int startY) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    8 + column * 18, startY + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, startY + 58));
        }
    }

    @Override
    public boolean canInteractWith(PlayerEntity player) {
        return machine == null || (machine.getWorld() != null
            && player.getDistanceSq(machine.getPos().getX() + 0.5D,
                machine.getPos().getY() + 0.5D, machine.getPos().getZ() + 0.5D) <= 64.0D);
    }

    public TileMachineBase getMachine() {
        return machine;
    }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot != null && slot.getHasStack()) {
            ItemStack stack = slot.getStack();
            copy = stack.copy();
            int machineSlots = machineInventory.getSizeInventory();
            if (index < machineSlots) {
                if (!this.mergeItemStack(stack, machineSlots, this.inventorySlots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.mergeItemStack(stack, 0, machineSlots, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.putStack(ItemStack.EMPTY);
            } else {
                slot.onSlotChanged();
            }
        }
        return copy;
    }
}
