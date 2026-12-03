package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.machine.TileTempering;
import dev.almuddaththir.mex.registry.MexContainers;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

/**
 * Container for the Tempering Furnace: weapon, catalyst, fuel and output, with each slot
 * validating the same rules the machine uses so nothing can be placed that would never work.
 */
public class TemperingContainer extends MachineContainerBase {
    /** Server side. */
    public TemperingContainer(int windowId, PlayerInventory playerInventory, TileTempering machine) {
        super(MexContainers.TEMPERING.get(), windowId, playerInventory,
            new MachineInventoryWrapper(machine), machine, machine.getItems().size(),
            machine.getPos());
        layoutSlots(playerInventory, machine);
    }

    /** Client side: the server tells us the real slot count through the open-GUI buffer. */
    public TemperingContainer(int windowId, PlayerInventory playerInventory,
                              net.minecraft.util.math.BlockPos machinePos, int machineSlots) {
        super(MexContainers.TEMPERING.get(), windowId, playerInventory,
            new Inventory(Math.max(1, machineSlots)), null, Math.max(1, machineSlots), machinePos);
        layoutSlots(playerInventory, null);
    }

    private void layoutSlots(PlayerInventory playerInventory, TileTempering machine) {
        addSlot(new ValidatedSlot(machineInventory, TileTempering.SLOT_WEAPON, 44, 20, machine));
        addSlot(new ValidatedSlot(machineInventory, TileTempering.SLOT_CATALYST, 68, 20, machine));
        addSlot(new ValidatedSlot(machineInventory, TileTempering.SLOT_FUEL, 92, 20, machine));
        addSlot(new OutputSlot(machineInventory, TileTempering.SLOT_OUTPUT, 140, 20));
        addPlayerSlots(playerInventory, 84);
    }

    private static final class ValidatedSlot extends Slot {
        private final TileTempering machine;

        ValidatedSlot(net.minecraft.inventory.IInventory inventory, int index, int x, int y,
                      TileTempering machine) {
            super(inventory, index, x, y);
            this.machine = machine;
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return machine == null || machine.canInsertIntoSlot(getSlotIndex(), stack);
        }
    }

    /** The output slot can be taken from but never filled by hand or hopper. */
    private static final class OutputSlot extends Slot {
        OutputSlot(net.minecraft.inventory.IInventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return false;
        }
    }
}
