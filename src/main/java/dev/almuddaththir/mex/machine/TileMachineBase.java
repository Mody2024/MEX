package dev.almuddaththir.mex.machine;

import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.INamedContainerProvider;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.IIntArray;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Shared machinery for every MEX processing block.
 *
 * <p>Provides:</p>
 * <ul>
 *   <li>A real, persistent inventory exposed through {@code IItemHandler} so pipes,
 *       hoppers and other mods can automate it.</li>
 *   <li>A tick loop that advances processing only when a recipe matches.</li>
 *   <li>Heat tracking with too-cold / optimal / overheated quality outcomes.</li>
 *   <li>Progress and heat synced to the GUI through {@link IIntArray}.</li>
 * </ul>
 */
public abstract class TileMachineBase extends TileEntity
    implements ITickableTileEntity, INamedContainerProvider {

    protected final NonNullList<ItemStack> items;
    protected final ItemStackHandler capabilityHandler;
    private final LazyOptional<ItemStackHandler> capability;
    protected final MachineHeat heat = new MachineHeat();
    protected int progress;
    protected int totalProgress;
    protected int quality;
    protected int fuel;
    protected int maxFuel;
    /** Installed upgrade module id, or empty when none. */
    protected String upgradeId = "";

    public final IIntArray fields = new IIntArray() {
        @Override
        public int get(int index) {
            switch (index) {
                case 0: return progress;
                case 1: return totalProgress;
                case 2: return heat.getHeat();
                case 3: return heat.getMaxHeat();
                case 4: return quality;
                case 5: return fuel;
                case 6: return maxFuel;
                default: return 0;
            }
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0: progress = value; break;
                case 1: totalProgress = value; break;
                case 2: heat.addHeat(value - heat.getHeat()); break;
                case 3: heat.setMaxHeat(value); break;
                case 4: quality = value; break;
                case 5: fuel = value; break;
                case 6: maxFuel = value; break;
                default: break;
            }
        }

        @Override
        public int size() {
            return 7;
        }
    };

    protected TileMachineBase(TileEntityType<?> type, int slotCount) {
        super(type);
        this.items = NonNullList.withSize(slotCount, ItemStack.EMPTY);
        // One canonical inventory: the GUI and Forge automation capabilities both
        // operate directly on the same list. A shadow ItemStackHandler can lose items
        // when GUI changes and pipe insertions race between ticks.
        this.capabilityHandler = new ItemStackHandler(slotCount) {
            @Override
            public ItemStack getStackInSlot(int slot) {
                return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
            }

            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                if (slot < 0 || slot >= items.size()) {
                    throw new IndexOutOfBoundsException("Slot " + slot);
                }
                ItemStack value = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
                int limit = Math.min(value.getMaxStackSize(), getSlotLimit(slot));
                if (!value.isEmpty() && value.getCount() > limit) {
                    value.setCount(limit);
                }
                items.set(slot, value);
                onContentsChanged(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack.isEmpty() || slot < 0 || slot >= items.size() || !isItemValid(slot, stack)) {
                    return stack;
                }
                ItemStack existing = items.get(slot);
                int limit = Math.min(stack.getMaxStackSize(), getSlotLimit(slot));
                if (!existing.isEmpty()) {
                    if (!ItemStack.areItemsEqual(existing, stack) || !ItemStack.areItemStackTagsEqual(existing, stack)) {
                        return stack;
                    }
                    limit = Math.min(limit, existing.getMaxStackSize());
                }
                int room = limit - (existing.isEmpty() ? 0 : existing.getCount());
                if (room <= 0) {
                    return stack;
                }
                int moved = Math.min(room, stack.getCount());
                if (!simulate) {
                    ItemStack result = existing.isEmpty() ? stack.copy() : existing.copy();
                    if (existing.isEmpty()) result.setCount(moved);
                    else result.grow(moved);
                    items.set(slot, result);
                    onContentsChanged(slot);
                }
                if (moved == stack.getCount()) return ItemStack.EMPTY;
                ItemStack remainder = stack.copy();
                remainder.shrink(moved);
                return remainder;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (slot < 0 || slot >= items.size() || amount <= 0) return ItemStack.EMPTY;
                ItemStack existing = items.get(slot);
                if (existing.isEmpty()) return ItemStack.EMPTY;
                int extracted = Math.min(amount, existing.getCount());
                ItemStack result = existing.copy();
                result.setCount(extracted);
                if (!simulate) {
                    ItemStack remaining = existing.copy();
                    remaining.shrink(extracted);
                    items.set(slot, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
                    onContentsChanged(slot);
                }
                return result;
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot >= 0 && slot < items.size() ? items.get(slot).getMaxStackSize() : 0;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot >= 0 && slot < items.size() && TileMachineBase.this.isItemValid(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                TileMachineBase.this.markDirty();
            }
        };
        this.capability = LazyOptional.of(() -> capabilityHandler);
    }

    /** Machine id used for recipe lookup. */
    public abstract String getMachineId();

    /** GUI title. */
    protected abstract ITextComponent getDefaultName();

    protected abstract Container createContainer(int windowId, PlayerInventory inventory);

    protected boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    public MachineHeat getHeat() {
        return heat;
    }

    public int getProgress() {
        return progress;
    }

    public int getTotalProgress() {
        return totalProgress;
    }

    public int getQuality() {
        return quality;
    }

    public void setProgressDirect(int progress) {
        this.progress = progress;
    }

    @Override
    public void tick() {
        if (world == null || world.isRemote) {
            return;
        }
        tickHeat();
        boolean processing = canProcess();
        if (processing) {
            tickProcessing();
        } else if (progress > 0) {
            progress = Math.max(0, progress - 2);
        }
        boolean active = processing || fuel > 0;
        updateLitState(active);
        if (active && this.world.getGameTime() % 12L == 0L && this.world.rand.nextFloat() < 0.45F) {
            // Working machines smoke from the top and shed sparks from the front.
            double x = this.pos.getX() + 0.2D + this.world.rand.nextDouble() * 0.6D;
            double z = this.pos.getZ() + 0.2D + this.world.rand.nextDouble() * 0.6D;
            double y = this.pos.getY() + 1.02D;
            if (fuel > 0) {
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.LARGE_SMOKE, 2, 0.18D, 0.005D);
                if (this.world.rand.nextFloat() < 0.35F) {
                    dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                        net.minecraft.particles.ParticleTypes.FLAME, 1, 0.12D, 0.01D);
                }
            } else if (this.world.rand.nextFloat() < 0.3F) {
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y - 0.4D, z,
                    net.minecraft.particles.ParticleTypes.CRIT, 2, 0.25D, 0.03D);
            }
        }
        if (world.getGameTime() % 20L == 0L) {
            markDirty();
        }
    }

    /** Keeps the block's LIT flag in sync with real activity (drives texture + light). */
    protected void updateLitState(boolean active) {
        if (world != null && !world.isRemote) {
            dev.almuddaththir.mex.block.MexMachineBlock.setLit(world, pos, active);
        }
    }

    protected void tickHeat() {
        if (hasFuel()) {
            burnFuel();
            heat.addHeat(Math.round(getHeatPerTick() * upgradeHeatFactor()));
        } else {
            heat.cool(getCoolPerTick());
        }
        if (heat.getHeat() > heat.getMaxHeat()) {
            heat.addHeat(heat.getMaxHeat() - heat.getHeat());
            if (world.rand.nextFloat() < 0.02F) {
                world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH,
                    SoundCategory.BLOCKS, 0.4F, 0.8F);
            }
        }
    }

    protected int getHeatPerTick() {
        return 6;
    }

    protected int getCoolPerTick() {
        return 3;
    }

    protected boolean hasFuel() {
        return false;
    }

    /** Returns the installed upgrade module, or null. */
    public MachineUpgrade getUpgrade() {
        return MachineUpgrade.byId(upgradeId);
    }

    public String getUpgradeId() {
        return upgradeId;
    }

    /** Installs (or removes) an upgrade module. Server-side only; persists in NBT. */
    public boolean installUpgrade(String id) {
        if (id != null && !id.isEmpty() && MachineUpgrade.byId(id) == null) {
            return false;
        }
        this.upgradeId = id == null ? "" : id;
        markDirty();
        if (world != null && !world.isRemote) {
            world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
        }
        return true;
    }

    protected float upgradeSpeedFactor() {
        MachineUpgrade upgrade = getUpgrade();
        return upgrade == null ? 1.0F : upgrade.getSpeedFactor();
    }

    protected float upgradeHeatFactor() {
        MachineUpgrade upgrade = getUpgrade();
        return upgrade == null ? 1.0F : upgrade.getHeatFactor();
    }

    protected void burnFuel() {
    }

    protected boolean canProcess() {
        MachineRecipeType recipe = currentRecipe();
        return recipe != null && heat.band() >= recipe.minHeatBand && hasOutputSpace(recipe);
    }

    protected boolean hasOutputSpace(MachineRecipeType recipe) {
        ItemStack out = items.get(getOutputSlot());
        return out.isEmpty() || (out.getItem() == recipe.output.getItem()
            && out.getCount() + recipe.output.getCount() <= out.getMaxStackSize());
    }

    protected void tickProcessing() {
        MachineRecipeType recipe = currentRecipe();
        if (recipe == null) {
            return;
        }
        totalProgress = recipe.processTicks;
        progress += Math.max(1, Math.round((1.0F + heat.progressMultiplier()) * upgradeSpeedFactor()));
        if (progress >= totalProgress) {
            finish(recipe);
            progress = 0;
        }
        if (world.getGameTime() % 10L == 0L) {
            markDirty();
        }
    }

    protected void finish(MachineRecipeType recipe) {
        // Quest/codex credit for the nearest player within machine range (server side only).
        creditNearbyPlayer();
        int timingBonus = 0;
        int delta = heat.qualityDelta(timingBonus);
        MachineUpgrade upgrade = getUpgrade();
        int newQuality = MathHelper.clamp(getBaseQuality() + delta
            + (upgrade == null ? 0 : Math.round(upgrade.getQualityFlat() * upgrade.getQualityFactor())), 1, 100);
        boolean scrap = world.rand.nextFloat() < heat.scrapChance();
        ItemStack output = scrap
            ? new ItemStack(dev.almuddaththir.mex.registry.MexItems.SLAG.get())
            : recipe.createOutput(newQuality);
        this.quality = newQuality;
        addOrDropOutput(output);
        consumeInputs(recipe);
        if (world.rand.nextFloat() < 0.6F) {
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE,
                SoundCategory.BLOCKS, 0.35F, 0.9F + world.rand.nextFloat() * 0.3F);
        }
        markDirty();
    }

    /** Grants MEX quest progress for using this machine to the closest player. */
    protected void creditNearbyPlayer() {
        if (world == null || world.isRemote) {
            return;
        }
        net.minecraft.entity.player.PlayerEntity player = world.getClosestPlayer(
            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8.0D, false);
        if (player != null) {
            dev.almuddaththir.mex.quest.QuestManager.progress(player,
                dev.almuddaththir.mex.quest.Quest.ObjectiveType.MACHINE_USE, getQuestMachineId(), 1);
            dev.almuddaththir.mex.codex.CodexProgress.unlock(player, "machine_" + getMachineId());
        }
    }

    /** Registry-style id used by quest objectives (defaults to the recipe id). */
    public String getQuestMachineId() {
        return getMachineId();
    }

    protected int getBaseQuality() {
        return 45;
    }

    protected void addOrDropOutput(ItemStack output) {
        int slot = getOutputSlot();
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            items.set(slot, output);
            capabilityHandler.setStackInSlot(slot, output.copy());
        } else if (existing.getItem() == output.getItem()
            && existing.getCount() + output.getCount() <= existing.getMaxStackSize()) {
            existing.grow(output.getCount());
            capabilityHandler.setStackInSlot(slot, existing.copy());
        } else {
            net.minecraft.inventory.InventoryHelper.spawnItemStack(world,
                pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, output);
        }
    }

    protected void consumeInputs(MachineRecipeType recipe) {
        for (int i = 0; i < getInputSlotCount(); i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) {
                stack.shrink(isCatalystSlot(i) ? 1 : Math.max(1, stack.getCount()));
                if (stack.getCount() <= 0) {
                    items.set(i, ItemStack.EMPTY);
                }
                capabilityHandler.setStackInSlot(i, items.get(i).copy());
            }
        }
    }

    protected abstract int getOutputSlot();

    protected abstract int getInputSlotCount();

    protected boolean isCatalystSlot(int slot) {
        return false;
    }

    @Nullable
    public MachineRecipeType currentRecipe() {
        dev.almuddaththir.mex.machine.MachineRecipes.init();
        java.util.List<MachineRecipeType> recipes =
            MachineRecipes.forMachine(getMachineId());
        if (recipes.isEmpty()) {
            return null;
        }
        ItemStack a = items.get(0);
        ItemStack b = items.size() > 1 ? items.get(1) : ItemStack.EMPTY;
        for (MachineRecipeType recipe : recipes) {
            if (recipe.matches(a, b)) {
                return recipe;
            }
        }
        return null;
    }

    public boolean isProcessing() {
        return progress > 0;
    }

    @Override
    public CompoundNBT write(CompoundNBT compound) {
        super.write(compound);
        ItemStackHelper.saveAllItems(compound, items, true);
        compound.putInt("Progress", progress);
        compound.putInt("Total", totalProgress);
        compound.putInt("Quality", quality);
        compound.putInt("Fuel", fuel);
        compound.putInt("MaxFuel", maxFuel);
        compound.putString("Upgrade", upgradeId);
        heat.write(compound);
        return compound;
    }

    @Override
    public void read(BlockState state, CompoundNBT compound) {
        super.read(state, compound);
        items.clear();
        ItemStackHelper.loadAllItems(compound, items);
        for (int i = 0; i < items.size() && i < capabilityHandler.getSlots(); i++) {
            capabilityHandler.setStackInSlot(i, items.get(i).copy());
        }
        progress = compound.getInt("Progress");
        totalProgress = compound.getInt("Total");
        quality = compound.getInt("Quality");
        fuel = compound.getInt("Fuel");
        maxFuel = compound.getInt("MaxFuel");
        upgradeId = compound.getString("Upgrade");
        heat.read(compound);
    }

    @Override
    public ITextComponent getDisplayName() {
        return getDefaultName();
    }

    @Nullable
    @Override
    public Container createMenu(int windowId, PlayerInventory playerInventory, PlayerEntity player) {
        return createContainer(windowId, playerInventory);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable net.minecraft.util.Direction side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return this.capability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void remove() {
        super.remove();
        this.capability.invalidate();
    }

    protected void spawnOutputs(PlayerEntity player) {
        if (world == null || world.isRemote) {
            return;
        }
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                net.minecraft.inventory.InventoryHelper.spawnItemStack(world,
                    pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, stack);
            }
        }
        items.clear();
    }

    /** Minecraft obtains the block state for loot purposes; kept for machine drops. */
    protected BlockState machineState() {
        return world == null ? Blocks.AIR.getDefaultState()
            : world.getBlockState(pos);
    }
}
