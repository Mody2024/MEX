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
 * <p>On the server the slots are backed by a live view over the entity's own inventory, so
 * pickups, station deposits and automation are visible in the GUI immediately and cannot be
 * overwritten when the screen closes. The client gets a detached inventory of the announced
 * size, which is normal container syncing.</p>
 */
public class VaultlingContainer extends Container {
    /** Rows shown at once; the screen pages through larger vaults. */
    public static final int ROWS = 4;
    public static final int COLUMNS = 9;
    public static final int PAGE_SIZE = ROWS * COLUMNS;
    private static final int PLAYER_Y = 18 + ROWS * 18 + 14;

    private final IInventory vaultInventory;
    private final int vaultlingEntityId;
    @Nullable
    private final VaultlingEntity vaultling;
    private int page;

    /** Server-side constructor. */
    public VaultlingContainer(int id, PlayerInventory playerInventory, VaultlingEntity vaultling) {
        this(id, playerInventory, vaultling.getInventoryView(), vaultling, vaultling.getEntityId());
    }

    /** Client-side constructor. */
    public VaultlingContainer(int id, PlayerInventory playerInventory, int size, int entityId) {
        this(id, playerInventory, new Inventory(Math.max(PAGE_SIZE, size)), null, entityId);
    }

    private VaultlingContainer(int id, PlayerInventory playerInventory, IInventory inventory,
                               @Nullable VaultlingEntity vaultling, int entityId) {
        super(MexContainers.VAULTLING.get(), id);
        this.vaultInventory = inventory;
        this.vaultlingEntityId = entityId;
        this.vaultling = vaultling;
        inventory.openInventory(playerInventory.player);

        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                final int index = row * COLUMNS + column;
                this.addSlot(new Slot(inventory, index, 8 + column * 18, 18 + row * 18) {
                    @Override
                    public boolean isEnabled() {
                        return this.slotNumber < vaultInventory.getSizeInventory();
                    }

                    @Override
                    public boolean isItemValid(ItemStack stack) {
                        if (vaultling == null) {
                            return true;
                        }
                        return vaultling.acceptsInSlot(index, stack);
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
                });
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    8 + column * 18, PLAYER_Y + row * 18));
            }
        }
        for (int column = 0; column < COLUMNS; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, PLAYER_Y + 58));
        }
    }

    public int getPage() {
        return page;
    }

    public int getPageCount() {
        return Math.max(1, (vaultInventory.getSizeInventory() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    public void setPage(int page) {
        this.page = Math.max(0, Math.min(getPageCount() - 1, page));
    }

    @Override
    public boolean canInteractWith(PlayerEntity player) {
        return vaultling == null
            ? player.world.isRemote
            : vaultling.isAlive() && vaultling.isOwner(player)
                && player.getDistanceSq(vaultling.getPosX(), vaultling.getPosY(),
                    vaultling.getPosZ()) <= 64.0D;
    }

    @Override
    public void onContainerClosed(PlayerEntity player) {
        super.onContainerClosed(player);
        // No push-back needed: the slots already are the entity inventory. Anything the
        // client left behind is dropped through the entity so items can never vanish.
        if (player.world.isRemote) {
            vaultInventory.closeInventory(player);
            return;
        }
        for (int i = 0; i < vaultInventory.getSizeInventory(); i++) {
            ItemStack stack = vaultInventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (vaultling == null) {
                net.minecraft.inventory.InventoryHelper.spawnItemStack(player.world,
                    player.getPosX(), player.getPosY(), player.getPosZ(), stack);
            } else if (i >= vaultling.getSlotCount()) {
                // Slot count shrank under the open GUI: keep the items rather than voiding.
                ItemStack remainder = vaultling.insert(stack);
                if (!remainder.isEmpty()) {
                    net.minecraft.inventory.InventoryHelper.spawnItemStack(player.world,
                        player.getPosX(), player.getPosY(), player.getPosZ(), remainder);
                }
                vaultInventory.setInventorySlotContents(i, ItemStack.EMPTY);
            }
        }
        vaultInventory.closeInventory(player);
    }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot != null && slot.getHasStack() && slot.canTakeStack(player)) {
            ItemStack stack = slot.getStack();
            copy = stack.copy();
            int vaultSlots = vaultInventory.getSizeInventory();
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

    public int getVaultlingEntityId() {
        return vaultlingEntityId;
    }

    public IInventory getVaultInventory() {
        return vaultInventory;
    }

    @Nullable
    public VaultlingEntity getVaultling() {
        return vaultling;
    }
}
