package dev.almuddaththir.mex.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import dev.almuddaththir.mex.entity.VaultlingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Owner-claimed storage hub that linked inventories pull from.
 *
 * <p>Deposits go through the Vaultling's own insert path, so filters, protected items and
 * per-slot capacity apply here exactly as they do in the GUI. The station never reaches into
 * the raw slot list and never writes a stack back that the vault did not hand it.</p>
 */
public final class TileVaultStation extends TileEntity {
    private static final int MAX_LINKS = 16;

    private UUID owner;
    private final List<BlockPos> links = new ArrayList<>();
    private int depositedTotal;

    public TileVaultStation() {
        super(dev.almuddaththir.mex.registry.MexTiles.VAULT_STATION.get());
    }

    public boolean isOwner(net.minecraft.entity.player.PlayerEntity player) {
        return owner == null || owner.equals(player.getUniqueID());
    }

    public boolean claim(net.minecraft.entity.player.PlayerEntity player) {
        if (!isOwner(player)) {
            return false;
        }
        if (owner == null) {
            owner = player.getUniqueID();
            markDirty();
        }
        return true;
    }

    public boolean link(BlockPos target, net.minecraft.entity.player.PlayerEntity player) {
        if (!claim(player) || target.equals(pos) || world == null || !world.isBlockLoaded(target)) {
            return false;
        }
        TileEntity tile = world.getTileEntity(target);
        if (tile == null || !tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                null).isPresent()) {
            return false;
        }
        if (!links.contains(target)) {
            if (links.size() >= MAX_LINKS) {
                return false;
            }
            links.add(target);
            markDirty();
        }
        return true;
    }

    public boolean unlink(BlockPos target, net.minecraft.entity.player.PlayerEntity player) {
        if (!isOwner(player)) {
            return false;
        }
        boolean removed = links.remove(target);
        if (removed) {
            markDirty();
        }
        return removed;
    }

    public List<BlockPos> getLinks() {
        return new ArrayList<>(links);
    }

    public int getDepositedTotal() {
        return depositedTotal;
    }

    /**
     * Empties the Vaultling into every linked inventory.
     *
     * @return true when at least one item moved, which the Vaultling uses to decide whether
     *     to keep unloading or to settle down.
     */
    public boolean deposit(VaultlingEntity vaultling) {
        if (world == null || world.isRemote || owner == null
            || !owner.equals(vaultling.getOwnerId())) {
            return false;
        }
        boolean moved = false;
        for (BlockPos target : new ArrayList<>(links)) {
            if (!world.isBlockLoaded(target)) {
                continue;
            }
            TileEntity tile = world.getTileEntity(target);
            if (tile == null) {
                continue;
            }
            IItemHandler handler = tile
                .getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)
                .orElse(null);
            if (handler == null) {
                continue;
            }
            moved |= pushInto(handler, vaultling);
        }
        if (moved) {
            markDirty();
        }
        return moved;
    }

    private boolean pushInto(IItemHandler handler, VaultlingEntity vaultling) {
        boolean moved = false;
        for (int slot = 0; slot < vaultling.getSlotCount(); slot++) {
            ItemStack stack = vaultling.getSlotStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            // insertItemStacked may accept part of a stack; only shrink by what it took.
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(handler, stack, false);
            int taken = stack.getCount() - remainder.getCount();
            if (taken <= 0) {
                continue;
            }
            int before = stack.getCount();
            vaultling.shrinkSlot(slot, taken);
            // Guard against a handler that mutated the stack it was given.
            ItemStack after = vaultling.getSlotStack(slot);
            if (!after.isEmpty() && after.getCount() > before - taken) {
                after.setCount(Math.max(0, before - taken));
                if (after.getCount() == 0) {
                    vaultling.getInventory().set(slot, ItemStack.EMPTY);
                }
            }
            depositedTotal += taken;
            moved = true;
        }
        return moved;
    }

    @Override
    public CompoundNBT write(CompoundNBT tag) {
        super.write(tag);
        if (owner != null) {
            tag.putUniqueId("Owner", owner);
        }
        ListNBT list = new ListNBT();
        for (BlockPos link : links) {
            CompoundNBT entry = new CompoundNBT();
            entry.putLong("Pos", link.toLong());
            list.add(entry);
        }
        tag.put("Links", list);
        tag.putInt("Deposited", depositedTotal);
        return tag;
    }

    @Override
    public void read(net.minecraft.block.BlockState state, CompoundNBT tag) {
        super.read(state, tag);
        owner = tag.hasUniqueId("Owner") ? tag.getUniqueId("Owner") : null;
        links.clear();
        ListNBT list = tag.getList("Links", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < MAX_LINKS; i++) {
            links.add(BlockPos.fromLong(list.getCompound(i).getLong("Pos")));
        }
        depositedTotal = tag.getInt("Deposited");
    @Override public void read(net.minecraft.block.BlockState state, CompoundNBT tag) {
        super.read(state, tag);owner=tag.hasUniqueId("Owner")?tag.getUniqueId("Owner"):null;links.clear();
        ListNBT list=tag.getList("Links",Constants.NBT.TAG_COMPOUND);for(int i=0;i<list.size()&&i<16;i++)links.add(BlockPos.fromLong(list.getCompound(i).getLong("Pos")));
    }
}
