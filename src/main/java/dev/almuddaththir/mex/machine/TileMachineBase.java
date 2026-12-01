package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.MexConfig;
import dev.almuddaththir.mex.registry.MexItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.INamedContainerProvider;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.nbt.StringNBT;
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
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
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
 *   <li>Progress, heat, fuel, energy and module state synced to the GUI through one
 *       {@link IIntArray} that exists on <em>both</em> sides, so the client never reads
 *       a tile entity it does not have.</li>
 *   <li>Forge Energy (FE / RF) intake: any machine can run from a cable instead of
 *       solid fuel, through the standard {@link IEnergyStorage} capability.</li>
 *   <li>A small module rack: several upgrade modules stack their trade-offs.</li>
 * </ul>
 */
public abstract class TileMachineBase extends TileEntity
    implements ITickableTileEntity, INamedContainerProvider {

    /** Indices into the GUI data array. Shared by server and client containers. */
    public static final int FIELD_COUNT = 12;
    public static final int F_PROGRESS = 0;
    public static final int F_TOTAL = 1;
    public static final int F_HEAT = 2;
    public static final int F_MAX_HEAT = 3;
    public static final int F_QUALITY = 4;
    public static final int F_FUEL = 5;
    public static final int F_MAX_FUEL = 6;
    public static final int F_ENERGY = 7;
    public static final int F_MAX_ENERGY = 8;
    public static final int F_PREVIEW_A = 9;
    public static final int F_PREVIEW_B = 10;
    public static final int F_PREVIEW_C = 11;

    /** How many upgrade modules a machine can hold at once. */
    public static final int UPGRADE_SLOTS = 3;

    protected final NonNullList<ItemStack> items;
    protected final ItemStackHandler capabilityHandler;
    private final LazyOptional<ItemStackHandler> capability;
    private final LazyOptional<IEnergyStorage> energyCapability;
    protected final MachineHeat heat = new MachineHeat();
    protected int progress;
    protected int totalProgress;
    protected int quality;
    protected int fuel;
    protected int maxFuel;
    /** Forge Energy buffer, in FE. Filled by any mod that pushes energy. */
    protected int energy;
    protected int maxEnergy;
    /** Installed upgrade module ids, one per rack slot ("" = empty). */
    private final String[] upgrades = new String[UPGRADE_SLOTS];
    /** True during a tick in which the machine consumed FE instead of solid fuel. */
    private boolean ranOnEnergy;
    /** Ticks of work left on the fuel item currently burning. */
    private int fuelTicksRemaining;

    public final IIntArray fields = new IIntArray() {
        @Override
        public int get(int index) {
            switch (index) {
                case F_PROGRESS: return progress;
                case F_TOTAL: return totalProgress;
                case F_HEAT: return heat.getHeat();
                case F_MAX_HEAT: return heat.getMaxHeat();
                case F_QUALITY: return quality;
                case F_FUEL: return fuel;
                case F_MAX_FUEL: return maxFuel;
                case F_ENERGY: return energy;
                case F_MAX_ENERGY: return maxEnergy;
                default: return getPreviewField(index - F_PREVIEW_A);
            }
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case F_PROGRESS: progress = value; break;
                case F_TOTAL: totalProgress = value; break;
                case F_HEAT: heat.addHeat(value - heat.getHeat()); break;
                case F_MAX_HEAT: heat.setMaxHeat(value); break;
                case F_QUALITY: quality = value; break;
                case F_FUEL: fuel = value; break;
                case F_MAX_FUEL: maxFuel = value; break;
                case F_ENERGY: energy = value; break;
                case F_MAX_ENERGY: maxEnergy = value; break;
                default: setPreviewField(index - F_PREVIEW_A, value); break;
            }
        }

        @Override
        public int size() {
            return FIELD_COUNT;
        }
    };

    /** Machines with a preview (the Assembly Station) override these three slots. */
    protected int getPreviewField(int index) {
        return 0;
    }

    protected void setPreviewField(int index, int value) {
    }

    protected TileMachineBase(TileEntityType<?> type, int slotCount) {
        super(type);
        this.items = NonNullList.withSize(slotCount, ItemStack.EMPTY);
        for (int i = 0; i < UPGRADE_SLOTS; i++) {
            this.upgrades[i] = "";
        }
        this.maxEnergy = energyCapacity();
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
                ItemStack value = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
                int limit = Math.max(1, Math.min(value.getMaxStackSize(), getSlotLimit(slot)));
                if (!value.isEmpty() && value.getCount() > limit) {
                    value.setCount(limit);
                }
                items.set(slot, value);
                onContentsChanged(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack == null || stack.isEmpty() || slot < 0 || slot >= items.size()
                    || !isItemValid(slot, stack)) {
                    return stack;
                }
                ItemStack existing = items.get(slot);
                int limit = Math.min(stack.getMaxStackSize(), getSlotLimit(slot));
                if (!existing.isEmpty()) {
                    if (!ItemStack.areItemsEqual(existing, stack)
                        || !ItemStack.areItemStackTagsEqual(existing, stack)) {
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
                    if (existing.isEmpty()) {
                        result.setCount(moved);
                    } else {
                        result.grow(moved);
                    }
                    items.set(slot, result);
                    onContentsChanged(slot);
                }
                if (moved == stack.getCount()) {
                    return ItemStack.EMPTY;
                }
                ItemStack remainder = stack.copy();
                remainder.shrink(moved);
                return remainder;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (slot < 0 || slot >= items.size() || amount <= 0) {
                    return ItemStack.EMPTY;
                }
                ItemStack existing = items.get(slot);
                if (existing.isEmpty()) {
                    return ItemStack.EMPTY;
                }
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
                if (slot < 0 || slot >= items.size()) {
                    return 0;
                }
                ItemStack existing = items.get(slot);
                // ItemStack.EMPTY reports a max stack size of 0, which would make every
                // empty machine slot refuse automation inserts.
                return existing.isEmpty() ? 64 : existing.getMaxStackSize();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot >= 0 && slot < items.size()
                    && TileMachineBase.this.isItemValid(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                TileMachineBase.this.markDirty();
            }
        };
        this.capability = LazyOptional.of(() -> capabilityHandler);
        this.energyCapability = LazyOptional.of(() -> new EnergyReceiver());
    }

    /** Forge Energy intake: machines only ever receive, never push power back out. */
    private final class EnergyReceiver implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (!energyIntegration() || maxReceive <= 0 || maxEnergy <= 0) {
                return 0;
            }
            int accepted = Math.min(maxReceive, maxEnergy - energy);
            if (accepted <= 0) {
                return 0;
            }
            if (!simulate) {
                energy += accepted;
                markDirty();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return maxEnergy;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return energyIntegration();
        }
    }

    // ------------------------------------------------------------------ config

    public static boolean energyIntegration() {
        return MexConfig.COMMON.energyIntegration.get();
    }

    public static int energyCapacity() {
        return Math.max(0, MexConfig.COMMON.energyCapacity.get());
    }

    public static int energyPerTick() {
        return Math.max(1, MexConfig.COMMON.energyPerTick.get());
    }

    // ------------------------------------------------------------------ identity

    /** Machine id used for recipe lookup. */
    public abstract String getMachineId();

    /** GUI title. */
    protected abstract ITextComponent getDefaultName();

    protected abstract Container createContainer(int windowId, PlayerInventory inventory);

    protected boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    /** Public view of the slot rules, used by the inventory wrapper for GUI placement. */
    public boolean isSlotItemValid(int slot, ItemStack stack) {
        return slot >= 0 && slot < items.size() && isItemValid(slot, stack);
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

    public int getEnergy() {
        return energy;
    }

    public int getMaxEnergy() {
        return maxEnergy;
    }

    public void setProgressDirect(int progress) {
        this.progress = progress;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        if (world == null || world.isRemote) {
            return;
        }
        ranOnEnergy = false;
        tickHeat();
        boolean processing = canProcess();
        if (processing) {
            tickProcessing();
        } else if (progress > 0) {
            progress = Math.max(0, progress - 2);
        }
        boolean active = processing || fuel > 0 || ranOnEnergy;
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
            } else {
                // FE-powered machines hiss sparks instead of smoke.
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y - 0.3D, z,
                    net.minecraft.particles.ParticleTypes.CRIT, 2, 0.22D, 0.02D);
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
        } else if (hasEnergy()) {
            // Cable power substitutes for solid fuel one tick at a time.
            ranOnEnergy = true;
            energy = Math.max(0, energy - energyPerTick());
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

    /** Slot that holds solid fuel, or -1 for machines that never burn any. */
    protected int fuelSlot() {
        return -1;
    }

    /** Ticks of work one unit of fuel buys, before module modifiers. */
    protected int fuelTicksPerItem(ItemStack stack) {
        Item item = stack.getItem();
        if (item == MexItems.COKE.get()) {
            return 320;
        }
        if (item == net.minecraft.item.Items.BLAZE_POWDER) {
            return 120;
        }
        if (item == net.minecraft.item.Items.COAL_BLOCK) {
            return 1800;
        }
        return 200;
    }

    /** Solid fuel accepted by every MEX machine. */
    public static boolean isFuelItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item == net.minecraft.item.Items.COAL || item == net.minecraft.item.Items.CHARCOAL
            || item == net.minecraft.item.Items.COAL_BLOCK
            || item == net.minecraft.item.Items.BLAZE_POWDER
            || item == MexItems.COKE.get();
    }

    /** Solid fuel available right now (coal, coke, ...). */
    protected boolean hasFuel() {
        int slot = fuelSlot();
        if (slot < 0 || slot >= items.size()) {
            return false;
        }
        return fuelTicksRemaining > 0 || isFuelItem(items.get(slot));
    }

    /** True when the FE buffer can pay for this tick. */
    protected boolean hasEnergy() {
        return energyIntegration() && energy >= energyPerTick();
    }

    /**
     * Burns solid fuel one item at a time: a unit of fuel is worth
     * {@link #fuelTicksPerItem(ItemStack)} ticks of work, stretched by every fitted
     * Efficiency Core. Burning one item per tick (the old behaviour) emptied a stack of
     * coal in three seconds.
     */
    protected void burnFuel() {
        int slot = fuelSlot();
        if (slot < 0) {
            return;
        }
        if (fuelTicksRemaining <= 0) {
            ItemStack fuelStack = items.get(slot);
            if (!isFuelItem(fuelStack)) {
                return;
            }
            int ticks = Math.max(1, Math.round(fuelTicksPerItem(fuelStack) * fuelFactor()));
            fuelTicksRemaining = ticks;
            maxFuel = ticks;
            fuelStack.shrink(1);
            if (fuelStack.getCount() <= 0) {
                items.set(slot, ItemStack.EMPTY);
            }
        }
        fuelTicksRemaining--;
        fuel = Math.max(0, fuelTicksRemaining);
    }

    // ------------------------------------------------------------------ modules

    /**
     * Installs a module into the first free rack slot. Returns false when the rack is
     * full or when that module is already fitted (modules never stack with themselves).
     */
    public boolean installUpgrade(String id) {
        if (id == null || id.isEmpty() || MachineUpgrade.byId(id) == null) {
            return false;
        }
        if (hasUpgrade(id)) {
            return false;
        }
        for (int i = 0; i < upgrades.length; i++) {
            if (upgrades[i] == null || upgrades[i].isEmpty()) {
                upgrades[i] = id;
                afterUpgradeChange();
                return true;
            }
        }
        return false;
    }

    public boolean hasUpgrade(String id) {
        if (id == null) {
            return false;
        }
        for (String fitted : upgrades) {
            if (id.equals(fitted)) {
                return true;
            }
        }
        return false;
    }

    /** Removes the most recently fitted module and returns its id, or "" when empty. */
    public String removeLastUpgrade() {
        for (int i = upgrades.length - 1; i >= 0; i--) {
            if (upgrades[i] != null && !upgrades[i].isEmpty()) {
                String removed = upgrades[i];
                upgrades[i] = "";
                afterUpgradeChange();
                return removed;
            }
        }
        return "";
    }

    /** Removes one specific module (used when a rack slot is emptied by a packet). */
    public boolean removeUpgrade(String id) {
        for (int i = 0; i < upgrades.length; i++) {
            if (id != null && id.equals(upgrades[i])) {
                upgrades[i] = "";
                afterUpgradeChange();
                return true;
            }
        }
        return false;
    }

    private void afterUpgradeChange() {
        markDirty();
        if (world != null && !world.isRemote) {
            world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
        }
    }

    /** First fitted module, or null. Kept for callers that only care about one. */
    public MachineUpgrade getUpgrade() {
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null) {
                return upgrade;
            }
        }
        return null;
    }

    /** First fitted module id, or "" when the rack is empty. */
    public String getUpgradeId() {
        MachineUpgrade upgrade = getUpgrade();
        return upgrade == null ? "" : upgrade.getId();
    }

    /** Every fitted module id, in rack order. */
    public List<String> getUpgradeIds() {
        List<String> out = new ArrayList<>();
        for (String id : upgrades) {
            if (id != null && !id.isEmpty()) {
                out.add(id);
            }
        }
        return Collections.unmodifiableList(out);
    }

    public int getUpgradeCount() {
        return getUpgradeIds().size();
    }

    protected float upgradeSpeedFactor() {
        float factor = 1.0F;
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null) {
                factor *= upgrade.getSpeedFactor();
            }
        }
        return factor;
    }

    protected float upgradeHeatFactor() {
        float factor = 1.0F;
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null) {
                factor *= upgrade.getHeatFactor();
            }
        }
        return factor;
    }

    protected float upgradeQualityFactor() {
        float factor = 1.0F;
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null) {
                factor *= upgrade.getQualityFactor();
            }
        }
        return factor;
    }

    protected float upgradeQualityFlat() {
        float total = 0.0F;
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null) {
                total += upgrade.getQualityFlat();
            }
        }
        return total;
    }

    protected float upgradeFuelFactor() {
        float factor = 1.0F;
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null) {
                factor *= upgrade.getFuelFactor();
            }
        }
        return factor;
    }

    protected boolean upgradeBonusOutput() {
        for (String id : upgrades) {
            MachineUpgrade upgrade = MachineUpgrade.byId(id);
            if (upgrade != null && upgrade.isBonusOutput()) {
                return true;
            }
        }
        return false;
    }

    /** Modules fitted to a machine that burns solid fuel stretch each unit further. */
    protected float fuelFactor() {
        return upgradeFuelFactor();
    }

    // ------------------------------------------------------------------ processing

    protected boolean canProcess() {
        MachineRecipeType recipe = currentRecipe();
        return recipe != null && heat.band() >= recipe.minHeatBand && hasOutputSpace(recipe);
    }

    protected boolean hasOutputSpace(MachineRecipeType recipe) {
        ItemStack preview = recipe.createOutput(items.get(0), Math.max(1, getBaseQuality()));
        if (preview.isEmpty()) {
            return true;
        }
        ItemStack out = items.get(getOutputSlot());
        return out.isEmpty() || (out.getItem() == preview.getItem()
            && out.getCount() + preview.getCount() <= out.getMaxStackSize());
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
        int newQuality = MathHelper.clamp(getBaseQuality() + heat.qualityDelta(0)
            + Math.round(upgradeQualityFlat() * upgradeQualityFactor()), 1, 100);
        // Factory recipes transform the player's own item, so they can never turn into slag.
        boolean scrap = !recipe.hasOutputFactory()
            && world.rand.nextFloat() < heat.scrapChance();
        ItemStack output = scrap ? new ItemStack(MexItems.SLAG.get())
            : recipe.createOutput(items.get(0), newQuality);
        this.quality = newQuality;
        if (!output.isEmpty()) {
            addOrDropOutput(output);
            // The Output Expander occasionally pays out a second unit.
            if (!scrap && upgradeBonusOutput() && world.rand.nextFloat() < 0.25F
                && output.getMaxStackSize() > 1) {
                addOrDropOutput(output.copy());
            }
        }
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
        PlayerEntity player = world.getClosestPlayer(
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
        if (output == null || output.isEmpty()) {
            return;
        }
        int slot = getOutputSlot();
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            capabilityHandler.setStackInSlot(slot, output);
        } else if (existing.getItem() == output.getItem()
            && existing.getCount() + output.getCount() <= existing.getMaxStackSize()) {
            existing.grow(output.getCount());
            capabilityHandler.setStackInSlot(slot, existing);
        } else {
            net.minecraft.inventory.InventoryHelper.spawnItemStack(world,
                pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, output);
        }
    }

    /**
     * Consumes exactly what the recipe costs. Before this was fixed a machine ate the
     * whole input stack, so smelting one bronze ingot destroyed every copper in the slot.
     */
    protected void consumeInputs(MachineRecipeType recipe) {
        shrinkInput(0, recipe.getConsumeA());
        if (recipe.getConsumeB() > 0) {
            shrinkInput(1, isCatalystSlot(1) ? 1 : recipe.getConsumeB());
        }
    }

    private void shrinkInput(int slot, int amount) {
        if (slot < 0 || slot >= items.size() || amount <= 0) {
            return;
        }
        ItemStack stack = items.get(slot);
        if (stack.isEmpty()) {
            return;
        }
        stack.shrink(Math.min(amount, stack.getCount()));
        if (stack.getCount() <= 0) {
            items.set(slot, ItemStack.EMPTY);
        }
        capabilityHandler.setStackInSlot(slot, items.get(slot));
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
        ItemStack a = items.isEmpty() ? ItemStack.EMPTY : items.get(0);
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

    // ------------------------------------------------------------------ persistence

    @Override
    public CompoundNBT write(CompoundNBT compound) {
        super.write(compound);
        ItemStackHelper.saveAllItems(compound, items, true);
        compound.putInt("Progress", progress);
        compound.putInt("Total", totalProgress);
        compound.putInt("Quality", quality);
        compound.putInt("Fuel", fuel);
        compound.putInt("MaxFuel", maxFuel);
        compound.putInt("Energy", energy);
        compound.putInt("FuelTicks", fuelTicksRemaining);
        compound.putInt("MaxEnergy", maxEnergy);
        ListNBT rack = new ListNBT();
        for (String id : upgrades) {
            rack.add(StringNBT.valueOf(id == null ? "" : id));
        }
        compound.put("Upgrades", rack);
        compound.putString("Upgrade", getUpgradeId());
        heat.write(compound);
        return compound;
    }

    @Override
    public void read(BlockState state, CompoundNBT compound) {
        super.read(state, compound);
        items.clear();
        ItemStackHelper.loadAllItems(compound, items);
        for (int i = 0; i < items.size() && i < capabilityHandler.getSlots(); i++) {
            capabilityHandler.setStackInSlot(i, items.get(i));
        }
        progress = compound.getInt("Progress");
        totalProgress = compound.getInt("Total");
        quality = compound.getInt("Quality");
        fuel = compound.getInt("Fuel");
        maxFuel = compound.getInt("MaxFuel");
        energy = compound.getInt("Energy");
        fuelTicksRemaining = compound.getInt("FuelTicks");
        maxEnergy = compound.contains("MaxEnergy") ? compound.getInt("MaxEnergy") : energyCapacity();
        for (int i = 0; i < upgrades.length; i++) {
            upgrades[i] = "";
        }
        if (compound.contains("Upgrades", 9)) {
            ListNBT rack = compound.getList("Upgrades", 8);
            for (int i = 0; i < rack.size() && i < upgrades.length; i++) {
                upgrades[i] = rack.getString(i);
            }
        } else {
            // Worlds written before the rack existed store a single module id.
            String legacy = compound.getString("Upgrade");
            if (!legacy.isEmpty() && MachineUpgrade.byId(legacy) != null) {
                upgrades[0] = legacy;
            }
        }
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
        if (capability == CapabilityEnergy.ENERGY) {
            return this.energyCapability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void remove() {
        super.remove();
        this.capability.invalidate();
        this.energyCapability.invalidate();
    }

    /** Minecraft obtains the block state for loot purposes; kept for machine drops. */
    protected BlockState machineState() {
        return world == null ? Blocks.AIR.getDefaultState()
            : world.getBlockState(pos);
    }
}
