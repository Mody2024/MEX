package dev.almuddaththir.mex.container;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import dev.almuddaththir.mex.registry.MexContainers;
import javax.annotation.Nullable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

/**
 * Server/client container for the Vaultling companion.
 *
 * <p>Slots are backed by a copy-filter view over the entity inventory so the
 * client never mutates authoritative state directly: every change is mirrored
 * back through the entity on container close and on slot change.</p>
 */
public class VaultlingContainer extends Container {
    private static final int ROWS = 4;
    private final IInventory vaultInventory;
    private final int vaultlingEntityId;
    @Nullable
    private final VaultlingEntity vaultling;

    /** Server-side constructor. */
    public VaultlingContainer(int id, PlayerInventory playerInventory, VaultlingEntity vaultling) {
        this(id, playerInventory, new Inventory(vaultling.getSlotCount()), vaultling, vaultling.getEntityId());
        for (int i = 0; i < Math.min(vaultling.getSlotCount(), vaultInventory.getSizeInventory()); i++) {
            vaultInventory.setInventorySlotContents(i, vaultling.getInventory().get(i));
        }
    }

    /** Client-side constructor. */
    public VaultlingContainer(int id, PlayerInventory playerInventory, int size, int entityId) {
        this(id, playerInventory, new Inventory(Math.max(9, size)), null, entityId);
    }

    private VaultlingContainer(int id, PlayerInventory playerInventory, IInventory inventory,
                               @Nullable VaultlingEntity vaultling, int entityId) {
        super(MexContainers.VAULTLING.get(), id);
        this.vaultInventory = inventory;
        this.vaultlingEntityId = entityId;
        this.vaultling = vaultling;
        inventory.openInventory(playerInventory.player);

        int slots = inventory.getSizeInventory();
        int columns = 9;
        int startY = 18;
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < columns; column++) {
                int index = row * columns + column;
                if (index >= slots) {
                    break;
                }
                this.addSlot(new Slot(inventory, index, 8 + column * 18, startY + row * 18) {
                    @Override
                    public boolean isItemValid(ItemStack stack) {
                        return vaultling == null || !vaultling.isProtected(stack);
                    }
                });
            }
        }

        int playerY = startY + ROWS * 18 + 14;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    8 + column * 18, playerY + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, playerY + 58));
        }
    }

    @Override
    public boolean canInteractWith(PlayerEntity player) {
        return vaultling == null || (vaultling.isAlive() && vaultling.isOwner(player));
    }

    @Override
    public void onContainerClosed(PlayerEntity player) {
        super.onContainerClosed(player);
        if (vaultling != null && !player.world.isRemote) {
            for (int i = 0; i < vaultInventory.getSizeInventory(); i++) {
                ItemStack stack = vaultInventory.getStackInSlot(i);
                if (i < vaultling.getInventory().size()) {
                    vaultling.getInventory().set(i, stack);
                } else if (!stack.isEmpty()) {
                    vaultling.insert(stack);
                }
            }
            this.vaultInventory.closeInventory(player);
        }
    }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot != null && slot.getHasStack()) {
            ItemStack stack = slot.getStack();
            copy = stack.copy();
            int vaultSlots = this.vaultInventory.getSizeInventory();
            if (index < vaultSlots) {
                if (!this.mergeItemStack(stack, vaultSlots, this.inventorySlots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.mergeItemStack(stack, 0, vaultSlots, false)) {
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

    public int getVaultlingEntityId() { return vaultlingEntityId; }

    public IInventory getVaultInventory() {
        return vaultInventory;
    }
}
