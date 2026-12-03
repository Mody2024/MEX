package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.machine.TileAssembler;
import dev.almuddaththir.mex.registry.MexContainers;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Container;

/** Container for the MEX Assembler. */
public class AssemblerContainer extends MachineContainerBase {
    /** Server side. */
    public AssemblerContainer(int windowId, PlayerInventory playerInventory, TileAssembler machine) {
        super(MexContainers.ASSEMBLER.get(), windowId, playerInventory, machine.getItems().size() > 0
            ? new MachineInventoryWrapper(machine) : new Inventory(machine.getItems().size()), machine,
            machine.getItems().size(), machine.getPos());
        layoutSlots(playerInventory);
    }

    /** Client side: the server tells us the real slot count through the open-GUI buffer. */
    public AssemblerContainer(int windowId, PlayerInventory playerInventory,
                          net.minecraft.util.math.BlockPos machinePos, int machineSlots) {
        super(MexContainers.ASSEMBLER.get(), windowId, playerInventory,
            new Inventory(Math.max(1, machineSlots)), null, Math.max(1, machineSlots), machinePos);
        layoutSlots(playerInventory);
    }

    private void layoutSlots(PlayerInventory playerInventory) {
        layoutMachineSlots(this.machineInventory.getSizeInventory());
        addPlayerSlots(playerInventory, 84);
    }
}
