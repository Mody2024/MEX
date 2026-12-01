package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.machine.TileRune;
import dev.almuddaththir.mex.registry.MexContainers;
import javax.annotation.Nullable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Container;

/** Container for the MEX Rune. */
public class RuneContainer extends MachineContainerBase {
    /** Server side. */
    public RuneContainer(int windowId, PlayerInventory playerInventory, @Nullable TileRune machine) {
        super(MexContainers.RUNE.get(), windowId, playerInventory,
            machine != null ? new MachineInventoryWrapper(machine) : new Inventory(4), machine);
        layoutSlots(playerInventory);
    }

    /** Client side: used when the tile entity could not be resolved. */
    public RuneContainer(int windowId, PlayerInventory playerInventory) {
        this(windowId, playerInventory, null);
    }

    private void layoutSlots(PlayerInventory playerInventory) {
        int[] xs = {44, 68, 116, 140, 92, 20, 164};
        for (int i = 0; i < Math.min(4, this.machineInventory.getSizeInventory()); i++) {
            addMachineSlot(i, xs[Math.min(i, xs.length - 1)], 20 + (i >= 5 ? 20 : 0));
        }
        addPlayerSlots(playerInventory, 84);
    }
}
