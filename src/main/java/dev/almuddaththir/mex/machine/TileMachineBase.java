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

    /** Tracked values after the seven common machine fields (see {@link #getExtraFields()}). */
    public static final int EXTRA_FIELD_OFFSET = 7;
    /** Extra values every machine container reserves for subclasses. */
    public static final int EXTRA_FIELD_COUNT = 2;

    private static final IIntArray NO_EXTRA_FIELDS = new IIntArray() {
        @Override
        public int get(int index) {
            return 0;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int size() {
            return 0;
        }
    };

    /**
     * Machine-specific values synced to the GUI after {@link #fields} (for example the
     * Assembly Station's preview family/material). Empty by default.
     */
    public IIntArray getExtraFields() {
        return NO_EXTRA_FIELDS;
    }

    protected TileMachineBase(TileEntityType<?> type, int slotCount) {
        super(type);
        this.items = NonNullList.withSize(slotCount, ItemStack.EMPTY);
        // The GUI, item capability and processing loop must share one authoritative
        // inventory. Backing the handler with a separate list made hopper/pipe writes
        // invisible to processing and caused item duplication/desync.
        this.capabilityHandler = new ItemStackHandler(this.items) {
            @Override
            protected void onContentsChanged(int slot) {
                TileMachineBase.this.markDirty();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                // Automation must never fill the output slot; that is where results go and
                // an insertable output lets pipes void or duplicate finished items.
                if (slot < 0 || slot >= this.getSlots() || slot == TileMachineBase.this.getOutputSlot()) {
                    return false;
                }
                return TileMachineBase.this.isItemValid(slot, stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return Math.min(64, super.getSlotLimit(slot));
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

    /** Container-facing validation: same rules the item capability enforces. */
    public boolean canInsertIntoSlot(int slot, ItemStack stack) {
        return slot >= 0 && slot < items.size() && slot != getOutputSlot()
            && isItemValid(slot, stack);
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
        if (canProcess()) {
            tickProcessing();
        } else if (progress > 0) {
            progress = Math.max(0, progress - 2);
        }
        if (world.getGameTime() % 20L == 0L) {
            markDirty();
            spawnWorkingParticles();
        }
    }

    /**
     * Small, cheap work indicator: hot machines throw a spark and coal-fired ones smoke, so a
     * running line is readable across a workshop floor without opening every GUI. Server-side
     * only; the client just sees normal vanilla particles, so there is nothing to sync and the
     * client-side {@code particles} toggle is irrelevant here.
     */
    protected void spawnWorkingParticles() {
        if (world == null || heat.getHeat() <= 0) {
            return;
        }
        boolean working = canProcess();
        if (!working && progress <= 0) {
            return;
        }
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 1.0D;
        double z = pos.getZ() + 0.5D;
        if (heat.getHeat() > heat.getMaxHeat() * 3 / 4) {
            // Near overheating: sparks and smoke warn before the machine starts losing quality.
            world.addParticle(net.minecraft.particles.ParticleTypes.LAVA,
                x, y, z, 0.0D, 0.0D, 0.0D);
            world.addParticle(net.minecraft.particles.ParticleTypes.SMOKE,
                x, y, z, 0.0D, 0.01D, 0.0D);
        } else {
            world.addParticle(net.minecraft.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                x, y, z, 0.0D, 0.01D, 0.0D);
        }
    }

    /** Retained for source compatibility; the handler and machine now share storage. */
    protected void syncCapability() {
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
        return out.isEmpty() || canMergeOutput(out, recipe.output);
    }

    /** Output stacks must match in NBT as well as item/count before they may merge. */
    protected boolean canMergeOutput(ItemStack existing, ItemStack output) {
        return existing.getItem() == output.getItem()
            && ItemStack.areItemStackTagsEqual(existing, output)
            && existing.getCount() + output.getCount() <= existing.getMaxStackSize();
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
            : recipe.createOutput(newQuality, inputMaterialId());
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

    /**
     * Material stamped onto the grinder's second input (the head's own metal). The grinder
     * recipe is one generic "head + flint" entry, so without this every head came out with
     * no material and the Assembly Station silently used its preview material instead.
     */
    protected String inputMaterialId() {
        net.minecraft.item.ItemStack inputB = items.size() > 1 ? items.get(1) : ItemStack.EMPTY;
        if (inputB.isEmpty()) {
            return null;
        }
        net.minecraft.util.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries
            .ITEMS.getKey(inputB.getItem());
        return id == null ? null : id.toString();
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
            capabilityHandler.setStackInSlot(slot, output);
        } else if (canMergeOutput(existing, output)) {
            existing.grow(output.getCount());
            capabilityHandler.setStackInSlot(slot, existing);
        } else {
            net.minecraft.inventory.InventoryHelper.spawnItemStack(world,
                pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, output);
        }
    }

    protected void consumeInputs(MachineRecipeType recipe) {
        for (int i = 0; i < getInputSlotCount(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            int required;
            if (i == 0) {
                required = recipe.inputA.getCount();
            } else if (i == 1 && !recipe.inputB.isEmpty()) {
                required = recipe.inputB.getCount();
            } else {
                continue;
            }
            stack.shrink(isCatalystSlot(i) ? 1 : Math.max(1, required));
            if (stack.getCount() <= 0) {
                items.set(i, ItemStack.EMPTY);
            }
            capabilityHandler.setStackInSlot(i, items.get(i));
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
        saveHeat(compound);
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
        loadHeat(compound);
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

    /**
     * Heat persistence lives here rather than in {@link MachineHeat} so the heat model stays
     * free of Minecraft classes and can be exercised by the standalone logic checks.
     */
    private void saveHeat(CompoundNBT compound) {
        compound.putInt("Heat", heat.getHeat());
        compound.putInt("MaxHeat", heat.getMaxHeat());
    }

    private void loadHeat(CompoundNBT compound) {
        heat.setMaxHeat(Math.max(1, compound.getInt("MaxHeat")));
        heat.addHeat(compound.getInt("Heat") - heat.getHeat());
        if (heat.getHeat() < 0) {
            heat.addHeat(-heat.getHeat());
        }
    }
}
