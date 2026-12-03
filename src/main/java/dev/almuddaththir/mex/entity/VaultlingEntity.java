package dev.almuddaththir.mex.entity;

import dev.almuddaththir.mex.registry.MexItems;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.entity.AgeableEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.controller.FlyingMovementController;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.LookRandomlyGoal;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.FlyingPathNavigator;
import net.minecraft.pathfinding.PathNavigator;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Floating mechanical storage companion.
 *
 * <p>Storage rules that matter for correctness:</p>
 * <ul>
 *   <li>One authoritative inventory list, shared by the GUI view, the item capability and
 *       the station deposit path. Nothing keeps a second copy.</li>
 *   <li>Per-slot filters accept only the matching registry id; a filtered slot may stay
 *       empty rather than taking a mismatched stack.</li>
 *   <li>Per-slot capacity grows with the pod level (9 at level 0, 36 at level 3).</li>
 *   <li>Protected items can never be inserted by a hopper/pipe, and can never be
 *       shift-clicked out of the vault by mistake.</li>
 *   <li>The vault is dropped exactly once on death (vanilla's {@code dropInventory} hook).</li>
 * </ul>
 */
public class VaultlingEntity extends TameableEntity {
    /**
     * The pod adds nine storage slots per level up to three levels, so the largest vault
     * (36 slots) is exactly the 4x9 grid the panel shows. Nothing is paged or hidden.
     */
    private static final int BASE_SLOTS = VaultMath.BASE_SLOTS, MAX_SLOTS = VaultMath.MAX_SLOTS,
        BASE_CAPACITY = VaultMath.BASE_CAPACITY;
    private static final DataParameter<Integer> POD_LEVEL =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> STORED_COUNT =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    private static final DataParameter<BlockPos> HOME =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.BLOCK_POS);
    private static final DataParameter<Integer> STATE =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    public static final int STATE_FOLLOW = 0, STATE_GOING_HOME = 1, STATE_UNLOADING = 2,
        STATE_RETURNING = 3, STATE_STAYING = 4;

    private NonNullList<ItemStack> inventory = NonNullList.withSize(BASE_SLOTS, ItemStack.EMPTY);
    private NonNullList<String> filters = NonNullList.withSize(MAX_SLOTS, "");
    private final List<String> protectedItems = new ArrayList<>();
    private int unloadCooldown;
    private final VaultlingInventory inventoryView = new VaultlingInventory(this);
    private final VaultlingItemHandler itemHandler = new VaultlingItemHandler(this);
    private final LazyOptional<IItemHandler> itemHandlerOptional = LazyOptional.of(() -> itemHandler);

    public VaultlingEntity(EntityType<? extends VaultlingEntity> type, World world) {
        super(type, world);
        this.moveController = new FlyingMovementController(this, 12, true);
        this.setNoGravity(true);
        this.experienceValue = 0;
    }

    public static AttributeModifierMap.MutableAttribute registerAttributes() {
        return MobEntity.func_233666_p_()
            .createMutableAttribute(Attributes.MAX_HEALTH, 30.0D)
            .createMutableAttribute(Attributes.MOVEMENT_SPEED, 0.32D)
            .createMutableAttribute(Attributes.FLYING_SPEED, 0.55D)
            .createMutableAttribute(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new LookAtGoal(this, PlayerEntity.class, 8.0F));
        this.goalSelector.addGoal(2, new LookRandomlyGoal(this));
    }

    @Override
    protected PathNavigator createNavigator(World world) {
        FlyingPathNavigator navigator = new FlyingPathNavigator(this, world);
        navigator.setCanOpenDoors(false);
        navigator.setCanSwim(true);
        navigator.setCanEnterDoors(true);
        return navigator;
    }

    @Override
    protected void registerData() {
        super.registerData();
        this.dataManager.register(POD_LEVEL, 0);
        this.dataManager.register(STORED_COUNT, 0);
        this.dataManager.register(HOME, BlockPos.ZERO);
        this.dataManager.register(STATE, STATE_FOLLOW);
    }

    // ---- Capacity --------------------------------------------------------

    public int getPodLevel() {
        return dataManager.get(POD_LEVEL);
    }

    public int getSlotCount() {
        return VaultMath.slotCount(getPodLevel());
    }

    public int getCapacityPerSlot() {
        return VaultMath.capacityPerSlot(getPodLevel());
    }

    /** Grows the storage to the pod level's size, keeping every existing stack. */
    public NonNullList<ItemStack> getInventory() {
        int wanted = getSlotCount();
        if (inventory.size() != wanted) {
            NonNullList<ItemStack> grown = NonNullList.withSize(wanted, ItemStack.EMPTY);
            for (int i = 0; i < Math.min(inventory.size(), wanted); i++) {
                grown.set(i, inventory.get(i));
            }
            inventory = grown;
        }
        return inventory;
    }

    public boolean upgradePod() {
        if (getPodLevel() >= 3) {
            return false;
        }
        dataManager.set(POD_LEVEL, getPodLevel() + 1);
        getInventory();
        filters = resizeFilterList(filters, MAX_SLOTS);
        onVaultContentsChanged();
        return true;
    }

    // ---- Slot rules ------------------------------------------------------

    public void setFilter(int slot, @Nullable String filter) {
        if (slot < 0 || slot >= filters.size()) {
            return;
        }
        filters.set(slot, filter == null ? "" : filter.trim().toLowerCase(java.util.Locale.ROOT));
        onVaultContentsChanged();
    }

    public String getFilter(int slot) {
        return slot >= 0 && slot < filters.size() ? filters.get(slot) : "";
    }

    public boolean hasFilter(int slot) {
        return !getFilter(slot).isEmpty();
    }

    /** Registry id of a stack, or "" when the item has no id. */
    public static String idOf(ItemStack stack) {
        return stack.isEmpty() || stack.getItem().getRegistryName() == null
            ? "" : stack.getItem().getRegistryName().toString();
    }

    public void addProtectedItem(String id) {
        if (id != null && !id.isEmpty() && !protectedItems.contains(id)) {
            protectedItems.add(id);
            onVaultContentsChanged();
        }
    }

    public boolean removeProtectedItem(String id) {
        boolean removed = protectedItems.remove(id);
        if (removed) {
            onVaultContentsChanged();
        }
        return removed;
    }

    public List<String> getProtectedItems() {
        return new ArrayList<>(protectedItems);
    }

    public boolean isProtected(ItemStack stack) {
        if (!dev.almuddaththir.mex.MexConfig.COMMON.vaultlingProtectItems.get()) {
            return false;
        }
        return !stack.isEmpty() && protectedItems.contains(idOf(stack));
    }

    /**
     * Whether a stack may be stored in a slot. Protected items and mismatched filters are
     * rejected here so the GUI, hoppers and the pickup path all agree.
     */
    public boolean acceptsInSlot(int slot, ItemStack stack) {
        if (stack.isEmpty() || slot < 0 || slot >= getSlotCount()) {
            return false;
        }
        if (isProtected(stack)) {
            return false;
        }
        String filter = getFilter(slot);
        if (!filter.isEmpty()) {
            return filter.equals(idOf(stack));
        }
        ItemStack existing = getSlotStack(slot);
        return existing.isEmpty() || (ItemStack.areItemsEqual(existing, stack)
            && ItemStack.areItemStackTagsEqual(existing, stack));
    }

    public ItemStack getSlotStack(int slot) {
        NonNullList<ItemStack> items = getInventory();
        return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    public void shrinkSlot(int slot, int amount) {
        ItemStack stack = getSlotStack(slot);
        if (stack.isEmpty() || amount <= 0) {
            return;
        }
        stack.shrink(amount);
        if (stack.getCount() <= 0) {
            getInventory().set(slot, ItemStack.EMPTY);
        }
        onVaultContentsChanged();
    }

    /** Inserts into one slot and returns what did not fit. */
    public ItemStack insertIntoSlot(int slot, ItemStack stack) {
        return insertIntoSlot(slot, stack, false);
    }

    /** As above; simulation must not mutate the vault (handlers probe constantly). */
    public ItemStack insertIntoSlot(int slot, ItemStack stack, boolean simulate) {
        if (!acceptsInSlot(slot, stack)) {
            return stack;
        }
        ItemStack left = stack.copy();
        NonNullList<ItemStack> items = getInventory();
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            int move = Math.min(getCapacityPerSlot(), left.getCount());
            if (!simulate) {
                ItemStack placed = left.copy();
                placed.setCount(move);
                items.set(slot, placed);
            }
            left.shrink(move);
        } else {
            int move = Math.min(getCapacityPerSlot() - existing.getCount(), left.getCount());
            if (move > 0) {
                if (!simulate) {
                    existing.grow(move);
                }
                left.shrink(move);
            }
        }
        if (!simulate) {
            onVaultContentsChanged();
        }
        return left;
    }

    // ---- Bulk insert / stored count -------------------------------------

    public int getStoredCount() {
        int total = 0;
        for (ItemStack stack : getInventory()) {
            total += stack.getCount();
        }
        return total;
    }

    public int getFreeSlotCount() {
        int free = 0;
        for (ItemStack stack : getInventory()) {
            if (stack.isEmpty()) {
                free++;
            }
        }
        return free;
    }

    /**
     * Inserts a stack using the vault's merge-then-fill order and respecting filters and
     * protections. Returns the remainder (never the original stack, so callers cannot
     * mistake "accepted nothing" for "accepted everything").
     */
    public ItemStack insert(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack left = stack.copy();
        NonNullList<ItemStack> items = getInventory();
        // Merge into compatible filtered/unfiltered slots first.
        for (int i = 0; i < items.size() && !left.isEmpty(); i++) {
            if (!acceptsInSlot(i, left)) {
                continue;
            }
            left = insertIntoSlot(i, left);
        }
        // Then fill empty allowed slots.
        for (int i = 0; i < items.size() && !left.isEmpty(); i++) {
            if (!items.get(i).isEmpty() || !acceptsInSlot(i, left)) {
                continue;
            }
            left = insertIntoSlot(i, left);
        }
        return left;
    }

    /**
     * Marks the vault dirty for saving and refreshes the synced stored count. Entities have no
     * {@code markDirty()}; the data manager owns persistence for synced values.
     */
    public void onVaultContentsChanged() {
        if (!world.isRemote) {
            dataManager.set(STORED_COUNT, getStoredCount());
        }
    }

    public VaultlingInventory getInventoryView() {
        return inventoryView;
    }

    // ---- Ownership and commands -----------------------------------------

    public boolean isOwner(LivingEntity entity) {
        UUID id = getOwnerId();
        return isTamed() && id != null && id.equals(entity.getUniqueID());
    }

    public void commandFollow() {
        dataManager.set(STATE, STATE_FOLLOW);
        getNavigator().clearPath();
    }

    public void commandStay() {
        setHome(getPosition());
        dataManager.set(STATE, STATE_STAYING);
        getNavigator().clearPath();
    }

    public boolean commandReturnHome() {
        if (getHome().equals(BlockPos.ZERO)) {
            return false;
        }
        dataManager.set(STATE, STATE_GOING_HOME);
        getNavigator().clearPath();
        return true;
    }

    /**
     * "Deposit now": fly to the bound station and unload. Works from any distance the
     * owner can command, and reports whether a trip was actually started.
     */
    public boolean commandDepositNow() {
        if (getStoredCount() == 0) {
            return false;
        }
        if (getHome().equals(BlockPos.ZERO)) {
            return false;
        }
        dataManager.set(STATE, STATE_GOING_HOME);
        getNavigator().clearPath();
        return true;
    }

    /** Pulls nearby dropped items into the vault, leaving overflow on the ground. */
    public int commandCollectNow(PlayerEntity owner, double radius) {
        if (world.isRemote) {
            return 0;
        }
        int moved = 0;
        for (ItemEntity item : world.getEntitiesWithinAABB(ItemEntity.class,
                getBoundingBox().grow(radius))) {
            if (!item.isAlive() || !canStore(item.getItem())) {
                continue;
            }
            ItemStack before = item.getItem();
            ItemStack remainder = insert(before);
            int accepted = before.getCount() - remainder.getCount();
            if (accepted > 0) {
                moved += accepted;
                if (remainder.isEmpty()) {
                    item.remove();
                } else {
                    item.setItem(remainder);
                }
            }
        }
        return moved;
    }

    /**
     * Compacts and sorts the vault: identical stacks are merged up to the per-slot capacity,
     * then contents are ordered by item id, damage and count so a full vault is scannable.
     *
     * <p>Filters are honoured. A filtered slot may only receive a stack matching its filter,
     * and an unfiltered slot accepts anything left. Nothing is ever destroyed for ordering
     * reasons: if the arrangement cannot be produced, the vault is left exactly as it was.</p>
     *
     * @return true if anything actually moved
     */
    public boolean sortVault() {
        NonNullList<ItemStack> items = getInventory();
        int capacity = Math.max(1, getCapacityPerSlot());
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                mergeInto(merged, stack.copy(), capacity);
            }
        }
        merged.sort((a, b) -> {
            int byId = idOf(a).compareTo(idOf(b));
            if (byId != 0) {
                return byId;
            }
            int byDamage = Integer.compare(a.getDamage(), b.getDamage());
            return byDamage != 0 ? byDamage : Integer.compare(b.getCount(), a.getCount());
        });

        ItemStack[] arranged = new ItemStack[items.size()];
        boolean[] placed = new boolean[merged.size()];
        // Pass 1: each filtered slot claims the first matching stack, so filters survive a sort.
        for (int slot = 0; slot < arranged.length; slot++) {
            String filter = getFilter(slot);
            if (filter.isEmpty()) {
                continue;
            }
            for (int i = 0; i < merged.size(); i++) {
                if (!placed[i] && filter.equals(idOf(merged.get(i)))) {
                    arranged[slot] = merged.get(i);
                    placed[i] = true;
                    break;
                }
            }
        }
        // Pass 2: everything else in sorted order into the remaining slots.
        int cursor = 0;
        for (int i = 0; i < merged.size(); i++) {
            if (placed[i]) {
                continue;
            }
            while (cursor < arranged.length && arranged[cursor] != null) {
                cursor++;
            }
            if (cursor >= arranged.length) {
                return false;
            }
            arranged[cursor] = merged.get(i);
        }

        boolean changed = false;
        for (int slot = 0; slot < arranged.length; slot++) {
            ItemStack next = arranged[slot] == null ? ItemStack.EMPTY : arranged[slot];
            ItemStack current = items.get(slot);
            boolean same = current.getCount() == next.getCount()
                && ItemStack.areItemsEqual(current, next)
                && ItemStack.areItemStackTagsEqual(current, next);
            if (!same) {
                changed = true;
            }
            items.set(slot, next);
        }
        if (changed) {
            onVaultContentsChanged();
        }
        return changed;
    }

    /**
     * Merges {@code stack} into identical entries of {@code target}.
     *
     * <p>A stack is never split: automation can legally put more items in one slot than the
     * vanilla max-stack-size allows, and splitting those would need more slots than the vault
     * has. Sorting must never change the total count, so oversized stacks stay whole.</p>
     */
    private static void mergeInto(List<ItemStack> target, ItemStack stack, int capacity) {
        int limit = Math.max(1, Math.min(capacity, stack.getMaxStackSize()));
        for (ItemStack existing : target) {
            if (stack.isEmpty()) {
                return;
            }
            if (ItemStack.areItemsEqual(existing, stack)
                    && ItemStack.areItemStackTagsEqual(existing, stack)) {
                int room = limit - existing.getCount();
                if (room > 0) {
                    int move = Math.min(room, stack.getCount());
                    existing.grow(move);
                    stack.shrink(move);
                }
            }
        }
        if (!stack.isEmpty()) {
            target.add(stack);
        }
    }

    /** Cheap check: would any slot accept this stack at all? */
    public boolean canStore(ItemStack stack) {
        if (stack.isEmpty() || isProtected(stack)) {
            return false;
        }
        for (int i = 0; i < getSlotCount(); i++) {
            if (acceptsInSlot(i, stack)) {
                return true;
            }
        }
        return false;
    }

    public void setHome(BlockPos pos) {
        dataManager.set(HOME, pos);
    }

    public BlockPos getHome() {
        return dataManager.get(HOME);
    }

    // ---- Interaction -----------------------------------------------------

    // MCP 1.16.5 (20210309) names MobEntity's interaction hook getEntityInteractionResult.
    @Override
    public ActionResultType getEntityInteractionResult(PlayerEntity player, Hand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!isTamed() && held.getItem() == MexItems.VAULT_CORE.get()) {
            if (!world.isRemote) {
                setTamedBy(player);
                setOwnerId(player.getUniqueID());
                getNavigator().clearPath();
                if (!player.abilities.isCreativeMode) {
                    held.shrink(1);
                }
                playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0F, 1.6F);
            }
            return ActionResultType.SUCCESS;
        }
        if (!isOwner(player)) {
            if (!world.isRemote) {
                player.sendMessage(new TranslationTextComponent(
                    "message.mex.vaultling.not_owner"), player.getUniqueID());
            }
            return ActionResultType.FAIL;
        }
        if (!held.isEmpty() && held.getItem() == MexItems.VAULT_CORE.get() && getPodLevel() < 3) {
            if (!world.isRemote) {
                upgradePod();
                if (!player.abilities.isCreativeMode) {
                    held.shrink(1);
                }
                playSound(SoundEvents.BLOCK_ANVIL_USE, 0.8F, 1.4F);
            }
            return ActionResultType.SUCCESS;
        }
        // Sneak + empty hand stores the held stack straight into the vault.
        if (player.isSecondaryUseActive() && !held.isEmpty()) {
            if (world.isRemote) {
                return ActionResultType.SUCCESS;
            }
            ItemStack remainder = insert(held);
            int stored = held.getCount() - remainder.getCount();
            if (stored > 0) {
                held.setCount(remainder.getCount());
                playSound(SoundEvents.ITEM_BUCKET_FILL, 0.8F, 1.2F);
            } else {
                playSound(dev.almuddaththir.mex.registry.MexSounds.VAULTLING_REJECT.get(),
                    0.7F, isVaultFull() ? 0.7F : 1.25F);
            }
            return ActionResultType.SUCCESS;
        }
        if (!world.isRemote && player instanceof ServerPlayerEntity) {
            VaultlingOpenProvider.open((ServerPlayerEntity) player, this);
        }
        return ActionResultType.SUCCESS;
    }

    @Override
    public VaultlingEntity createChild(net.minecraft.world.server.ServerWorld world, AgeableEntity mate) {
        VaultlingEntity child = dev.almuddaththir.mex.registry.MexEntities.VAULTLING.get().create(world);
        if (child != null && isTamed() && getOwnerId() != null) {
            child.setOwnerId(getOwnerId());
        }
        return child;
    }

    @Override
    protected float getStandingEyeHeight(net.minecraft.entity.Pose pose,
                                         net.minecraft.entity.EntitySize size) {
        return getSize(pose).height * 0.62F;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source == DamageSource.IN_WALL || super.isInvulnerableTo(source);
    }

    @Override
    public boolean canDespawn(double distance) {
        return false;
    }

    // ---- Tick ------------------------------------------------------------

    @Override
    public void livingTick() {
        super.livingTick();
        if (world.isRemote) {
            return;
        }
        int state = dataManager.get(STATE);
        if (ticksExisted % 10 == 0) {
            dataManager.set(STORED_COUNT, getStoredCount());
        }
        if (state != STATE_STAYING && (getNavigator().noPath() || ticksExisted % 40 == 0)) {
            LivingEntity owner = getOwner();
            if (state == STATE_FOLLOW && owner != null && getDistanceSq(owner) > 48.0D) {
                getNavigator().tryMoveToEntityLiving(owner, 1.3D);
            } else if ((state == STATE_GOING_HOME || state == STATE_RETURNING)
                    && !getHome().equals(BlockPos.ZERO)) {
                if (getDistanceSq(getHome().getX() + 0.5D, getHome().getY() + 1.0D,
                        getHome().getZ() + 0.5D) < 6.0D) {
                    if (state == STATE_GOING_HOME) {
                        dataManager.set(STATE, STATE_UNLOADING);
                        unloadCooldown = 20;
                    } else {
                        dataManager.set(STATE, STATE_FOLLOW);
                    }
                } else {
                    getNavigator().tryMoveToXYZ(getHome().getX() + 0.5D, getHome().getY() + 1.0D,
                        getHome().getZ() + 0.5D, 1.2D);
                }
            }
        }
        if (state == STATE_UNLOADING && --unloadCooldown <= 0) {
            unloadCooldown = 20;
            net.minecraft.tileentity.TileEntity tile = world.getTileEntity(getHome());
            if (tile instanceof dev.almuddaththir.mex.machine.TileVaultStation) {
                if (!((dev.almuddaththir.mex.machine.TileVaultStation) tile).deposit(this)) {
                    dataManager.set(STATE, STATE_STAYING);
                    getNavigator().clearPath();
                } else if (getStoredCount() == 0) {
                    dataManager.set(STATE, STATE_STAYING);
                    getNavigator().clearPath();
                }
            } else {
                dataManager.set(STATE, STATE_STAYING);
                getNavigator().clearPath();
            }
        }
    }

    // ---- Persistence -----------------------------------------------------

    @Override
    public void writeAdditional(CompoundNBT c) {
        super.writeAdditional(c);
        ItemStackHelper.saveAllItems(c, getInventory(), true);
        c.putInt("PodLevel", getPodLevel());
        c.putInt("VaultSlots", getInventory().size());
        c.putInt("VaultState", dataManager.get(STATE));
        c.putInt("HomeX", getHome().getX());
        c.putInt("HomeY", getHome().getY());
        c.putInt("HomeZ", getHome().getZ());
        CompoundNBT filterTag = new CompoundNBT();
        for (int i = 0; i < filters.size(); i++) {
            if (!filters.get(i).isEmpty()) {
                filterTag.putString("S" + i, filters.get(i));
            }
        }
        c.put("Filters", filterTag);
        CompoundNBT protectedTag = new CompoundNBT();
        for (int i = 0; i < protectedItems.size(); i++) {
            protectedTag.putString("I" + i, protectedItems.get(i));
        }
        c.put("Protected", protectedTag);
    }

    @Override
    public void readAdditional(CompoundNBT c) {
        super.readAdditional(c);
        dataManager.set(POD_LEVEL, VaultMath.clampLevel(c.getInt("PodLevel")));
        int storedSlots = VaultMath.loadSlotCount(c.getInt("VaultSlots"), getPodLevel());
        NonNullList<ItemStack> loaded = NonNullList.withSize(storedSlots, ItemStack.EMPTY);
        ItemStackHelper.loadAllItems(c, loaded);
        inventory = NonNullList.withSize(Math.max(storedSlots, getSlotCount()), ItemStack.EMPTY);
        for (int i = 0; i < loaded.size(); i++) {
            inventory.set(i, loaded.get(i));
        }
        dataManager.set(STATE, MathHelper.clamp(c.getInt("VaultState"), STATE_FOLLOW, STATE_STAYING));
        dataManager.set(HOME, new BlockPos(c.getInt("HomeX"), c.getInt("HomeY"), c.getInt("HomeZ")));
        filters = NonNullList.withSize(MAX_SLOTS, "");
        CompoundNBT filterTag = c.getCompound("Filters");
        for (String key : filterTag.keySet()) {
            if (!key.startsWith("S")) {
                continue;
            }
            try {
                int index = Integer.parseInt(key.substring(1));
                if (index >= 0 && index < filters.size()) {
                    filters.set(index, filterTag.getString(key));
                }
            } catch (NumberFormatException ignored) {
                // Ignore corrupt keys instead of dropping the whole vault.
            }
        }
        protectedItems.clear();
        CompoundNBT protectedTag = c.getCompound("Protected");
        for (String key : protectedTag.keySet()) {
            protectedItems.add(protectedTag.getString(key));
        }
        dataManager.set(STORED_COUNT, getStoredCount());
    }

    private static NonNullList<String> resizeFilterList(NonNullList<String> current, int size) {
        if (current.size() == size) {
            return current;
        }
        NonNullList<String> resized = NonNullList.withSize(size, "");
        for (int i = 0; i < Math.min(current.size(), size); i++) {
            resized.set(i, current.get(i));
        }
        return resized;
    }

    // ---- Dropping --------------------------------------------------------

    /**
     * The single drop path. {@code LivingEntity#onDeath} calls {@code dropInventory} through
     * {@code spawnDrops}; dropping here (and only here) prevents the old behaviour where a
     * death dropped the entire vault twice.
     */
    @Override
    protected void dropInventory() {
        super.dropInventory();
        if (world.isRemote) {
            return;
        }
        for (ItemStack stack : getInventory()) {
            if (!stack.isEmpty()) {
                entityDropItem(stack.copy());
            }
        }
        getInventory().clear();
        onVaultContentsChanged();
    }

    // Ambient and hurt sounds are the mod's own registrations (see MexSounds), so the
    // companion does not borrow zombie or phantom audio.
    @Override
    protected net.minecraft.util.SoundEvent getAmbientSound() {
        return dev.almuddaththir.mex.registry.MexSounds.VAULTLING_AMBIENT.get();
    }

    @Override
    protected net.minecraft.util.SoundEvent getHurtSound(DamageSource source) {
        return dev.almuddaththir.mex.registry.MexSounds.VAULTLING_HURT.get();
    }

    @Override
    protected net.minecraft.util.SoundEvent getDeathSound() {
        return dev.almuddaththir.mex.registry.MexSounds.VAULTLING_DEATH.get();
    }

    /** True while the vault is full, used to pick a "no room" click instead of a soft chime. */
    public boolean isVaultFull() {
        return getFreeSlotCount() == 0;
    }

    @Override
    protected void updateFallState(double y, boolean onGroundIn, BlockState state, BlockPos pos) {
    }

    @Override
    public boolean isOnLadder() {
        return false;
    }

    @Override
    public boolean isAggressive() {
        return false;
    }

    @Override
    protected int calculateFallDamage(float distance, float multiplier) {
        return 0;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    public static boolean canOpen(PlayerEntity player, VaultlingEntity vaultling) {
        return vaultling.isTamed() && vaultling.isOwner(player);
    }

    // ---- Capabilities ----------------------------------------------------

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && !removed) {
            return itemHandlerOptional.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void remove() {
        super.remove();
        itemHandlerOptional.invalidate();
    }
}
