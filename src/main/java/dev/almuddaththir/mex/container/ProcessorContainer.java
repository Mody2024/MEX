package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.machine.TileProcessor;
import dev.almuddaththir.mex.registry.MexContainers;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Container;

/** Container for the MEX Processor. */
public class ProcessorContainer extends MachineContainerBase {
    /** Server side. */
    public ProcessorContainer(int windowId, PlayerInventory playerInventory, TileProcessor machine) {
        super(MexContainers.PROCESSOR.get(), windowId, playerInventory, machine.getItems().size() > 0
            ? new MachineInventoryWrapper(machine) : new Inventory(machine.getItems().size()), machine);
        layoutSlots(playerInventory);
    }

    /** Client side (no tile reference). */
    public ProcessorContainer(int windowId, PlayerInventory playerInventory) {
        super(MexContainers.PROCESSOR.get(), windowId, playerInventory, new Inventory(5), null);
        layoutSlots(playerInventory);
    }

    private void layoutSlots(PlayerInventory playerInventory) {
        int[] xs = {44, 68, 116, 140, 92, 20, 164};
        for (int i = 0; i < Math.min(5, this.machineInventory.getSizeInventory()); i++) {
            addMachineSlot(i, xs[Math.min(i, xs.length - 1)], 20 + (i >= 5 ? 20 : 0));
        }
        addPlayerSlots(playerInventory, 84);
    }
}
