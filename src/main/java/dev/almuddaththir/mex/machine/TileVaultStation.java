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
    /** Per-link routing rule, parallel to {@code links}. */
    private final List<RouteRule> rules = new ArrayList<>();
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

    /**
     * Links one container.
     *
     * <p>Only the targeted block is touched: the station never scans for nearby containers,
     * never force-loads a chunk, and refuses a link to a block that is not currently loaded or
     * has no item-handler capability. That keeps linking explicit and safe.</p>
     */
    public boolean link(BlockPos target, net.minecraft.entity.player.PlayerEntity player) {
        if (!claim(player) || target.equals(pos) || world == null || !world.isBlockLoaded(target)) {
            return false;
        }
        TileEntity tile = world.getTileEntity(target);
        if (tile == null || dev.almuddaththir.mex.compat.LootrGuard.isPersonalLootInventory(tile)
                || !tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                null).isPresent()) {
            return false;
        }
        if (!links.contains(target)) {
            if (links.size() >= MAX_LINKS) {
                return false;
            }
            links.add(target);
            rules.add(new RouteRule("", true, true));
            markDirty();
        }
        return true;
    }

    /** Routing rule for one link; filter is an item id or empty for "everything". */
    public static final class RouteRule {
        public String filter = "";
        /** May the Vaultling push matching items into this container? */
        public boolean acceptsDeposit = true;
        /** May the Vaultling pull from this container when collecting? */
        public boolean allowsCollect = true;

        public RouteRule() {
        }

        RouteRule(String filter, boolean acceptsDeposit, boolean allowsCollect) {
            this.filter = filter == null ? "" : filter;
            this.acceptsDeposit = acceptsDeposit;
            this.allowsCollect = allowsCollect;
        }

        public boolean matches(String itemId) {
            return filter.isEmpty() || filter.equals(itemId);
        }

        public CompoundNBT write() {
            CompoundNBT tag = new CompoundNBT();
            tag.putString("Filter", filter);
            tag.putBoolean("Deposit", acceptsDeposit);
            tag.putBoolean("Collect", allowsCollect);
            return tag;
        }

        public static RouteRule read(CompoundNBT tag) {
            return new RouteRule(tag.getString("Filter"), tag.getBoolean("Deposit"),
                tag.getBoolean("Collect"));
        }
    }

    private RouteRule ruleFor(int index) {
        while (rules.size() < links.size()) {
            rules.add(new RouteRule("", true, true));
        }
        return rules.get(index);
    }

    /** Routing rule of a linked container, or null if it is not linked. */
    public RouteRule getRule(BlockPos target) {
        int index = links.indexOf(target);
        return index < 0 ? null : ruleFor(index);
    }

    public boolean setRule(BlockPos target, RouteRule rule) {
        int index = links.indexOf(target);
        if (index < 0 || rule == null) {
            return false;
        }
        rules.set(index, rule);
        markDirty();
        return true;
    }

    public boolean unlink(BlockPos target, net.minecraft.entity.player.PlayerEntity player) {
        if (!isOwner(player)) {
            return false;
        }
        int index = links.indexOf(target);
        boolean removed = index >= 0;
        if (removed) {
            links.remove(index);
            if (index < rules.size()) {
                rules.remove(index);
            }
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
        for (int i = 0; i < links.size(); i++) {
            BlockPos target = links.get(i);
            RouteRule rule = ruleFor(i);
            if (!rule.acceptsDeposit) {
                continue;
            }
            // Respect unloaded containers: no chunk is ever forced to load for a deposit.
            if (!world.isBlockLoaded(target)) {
                continue;
            }
            TileEntity tile = world.getTileEntity(target);
            if (tile == null || dev.almuddaththir.mex.compat.LootrGuard.isPersonalLootInventory(tile)) {
                // A Lootr chest holds one player's loot; treating it as shared storage would
                // turn personal loot into shared storage and duplicate it across players.
                continue;
            }
            IItemHandler handler = tile
                .getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)
                .orElse(null);
            if (handler == null) {
                continue;
            }
            moved |= pushInto(handler, vaultling, rule);
        }
        if (moved) {
            markDirty();
            world.playSound(null, pos,
                dev.almuddaththir.mex.registry.MexSounds.VAULTLING_DEPOSIT.get(),
                net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 1.0F);
        }
        return moved;
    }

    private boolean pushInto(IItemHandler handler, VaultlingEntity vaultling, RouteRule rule) {
        boolean moved = false;
        for (int slot = 0; slot < vaultling.getSlotCount(); slot++) {
            ItemStack stack = vaultling.getSlotStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!rule.matches(VaultlingEntity.idOf(stack))) {
                // Routed elsewhere: a filtered link only receives what it asked for.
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
        for (int i = 0; i < links.size(); i++) {
            CompoundNBT entry = new CompoundNBT();
            entry.putLong("Pos", links.get(i).toLong());
            entry.put("Rule", ruleFor(i).write());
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
        rules.clear();
        ListNBT list = tag.getList("Links", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < MAX_LINKS; i++) {
            CompoundNBT entry = list.getCompound(i);
            links.add(BlockPos.fromLong(entry.getLong("Pos")));
            // Old saves have no Rule tag: an empty filter that accepts deposits is exactly
            // the behaviour those saves had, so upgrades keep working.
            rules.add(entry.contains("Rule") ? RouteRule.read(entry.getCompound("Rule"))
                : new RouteRule("", true, true));
        }
        depositedTotal = tag.getInt("Deposited");
    }
}
