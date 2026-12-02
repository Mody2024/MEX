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
 *
 * <p>The client never receives the tile, so its container is always built with the
 * slot count the server announced through the open-GUI buffer, and it tracks a local
 * mirror array. Vanilla's {@code Container#updateProgressBar} indexes the tracked-int
 * list by id, so a client container that tracked nothing would throw on the first
 * machine update and the GUI bars would never move. Both sides use
 * {@link #layoutMachineSlots(int)} so slot indices cannot drift.</p>
 */
public abstract class MachineContainerBase extends Container {
    protected final IInventory machineInventory;
    @Nullable
    protected final TileMachineBase machine;
    /** Number of machine slots this container was built with (server and client agree). */
    protected final int machineSlotCount;
    /**
     * Machine position. On the server this is the tile's own position; on the client it
     * is the position announced in the open-GUI buffer, which is the only handle the
     * screen has for sending validated GUI actions back to the server.
     */
    @Nullable
    protected final net.minecraft.util.math.BlockPos machinePos;
    /** Client-side mirror of the machine fields, filled by window-property updates. */
    public final FieldMirror clientFields = new FieldMirror();

    /** Simple mutable {@code IIntArray} the client can receive window properties into. */
    public static final class FieldMirror implements net.minecraft.util.IIntArray {
        public static final int SIZE = 7 + TileMachineBase.EXTRA_FIELD_COUNT;
        private final int[] values = new int[SIZE];

        @Override
        public int get(int index) {
            return index >= 0 && index < SIZE ? values[index] : 0;
        }

        @Override
        public void set(int index, int value) {
            if (index >= 0 && index < SIZE) {
                values[index] = value;
            }
        }

        @Override
        public int size() {
            return SIZE;
        }
    }

    protected MachineContainerBase(@Nullable ContainerType<?> type, int windowId,
                                   PlayerInventory playerInventory, IInventory inventory,
                                   @Nullable TileMachineBase machine, int machineSlotCount,
                                   @Nullable net.minecraft.util.math.BlockPos machinePos) {
        super(type, windowId);
        this.machinePos = machinePos != null ? machinePos
            : machine == null ? null : machine.getPos();
        this.machineInventory = inventory;
        this.machine = machine;
        this.machineSlotCount = machineSlotCount;
        if (machine != null) {
            this.trackIntArray(machine.fields);
            this.trackIntArray(machine.getExtraFields());
        } else {
            // Must track something: updateProgressBar(id, data) indexes this list.
            this.trackIntArray(clientFields);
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

    /**
     * Lays out exactly {@code slotCount} machine slots in one row. Called from both
     * constructors so a machine's server and client containers are identical.
     */
    protected void layoutMachineSlots(int slotCount) {
        int[] xs = {44, 68, 116, 140, 92, 20, 164};
        int count = Math.min(slotCount, xs.length);
        for (int i = 0; i < count; i++) {
            addMachineSlot(i, xs[i], 20);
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

    public int getMachineSlotCount() {
        return machineSlotCount;
    }

    /** Position used for GUI actions. Never null for a container opened by a machine. */
    public net.minecraft.util.math.BlockPos getMachinePos() {
        return machinePos == null ? net.minecraft.util.math.BlockPos.ZERO : machinePos;
    }

    public boolean hasMachinePos() {
        return machinePos != null;
    }

    /**
     * Synced machine values: the live server fields when the tile is present, the
     * mirrored client values otherwise.
     */
    public net.minecraft.util.IIntArray getMachineFields() {
        return machine != null ? machine.fields : clientFields;
    }

    /**
     * Machine-specific synced values (offset by {@link TileMachineBase#EXTRA_FIELD_OFFSET}).
     * The client reads the same positions out of its window-property mirror.
     */
    public net.minecraft.util.IIntArray getExtraFields() {
        return machine != null ? machine.getExtraFields() : clientFields;
    }

    /**
     * Reads the machine slot count the server wrote into the open-GUI buffer,
     * falling back to the machine's declared size for containers opened by other mods.
     */
    public static int readSlotCount(net.minecraft.network.PacketBuffer data, int fallback) {
        if (data == null || data.readableBytes() < 1) {
            return fallback;
        }
        int announced = data.readVarInt();
        return announced >= 1 && announced <= 7 ? announced : fallback;
    }

    /** Reads the machine position written ahead of the slot count. */
    public static net.minecraft.util.math.BlockPos readPos(net.minecraft.network.PacketBuffer data) {
        if (data == null || data.readableBytes() < 8) {
            return null;
        }
        return data.readBlockPos();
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
