package dev.almuddaththir.mex.entity;

import dev.almuddaththir.mex.registry.MexItems;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.controller.FlyingMovementController;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.LookRandomlyGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.entity.AgeableEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.FlyingPathNavigator;
import net.minecraft.pathfinding.PathNavigator;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Vaultling: a floating mechanical storage companion.
 *
 * <p>Design goals satisfied here:</p>
 * <ul>
 *   <li>Follows its owner and never fights.</li>
 *   <li>Owns a persistent, upgradeable inventory stored in entity NBT.</li>
 *   <li>Can be sent home to unload into any {@link IItemHandler} (vanilla chests,
 *       Iron Chests, Storage Drawers, modded inventories).</li>
 *   <li>Respects per-slot filters and a protected-item filter list.</li>
 *   <li>Rejects duplicate transfers by using capability insert/extract helpers, keeping
 *       items in the companion if the destination is full (no loss, no duplication).</li>
 *   <li>Ownership is UUID based so multiplayer players cannot steal another's Vaultling.</li>
 * </ul>
 */
public class VaultlingEntity extends TameableEntity {
    private static final int BASE_SLOTS = 9;
    private static final int MAX_SLOTS = 36;
    private static final int BASE_CAPACITY = 9;
    private static final DataParameter<Integer> POD_LEVEL =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> STORED_COUNT =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    private static final DataParameter<BlockPos> HOME =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.BLOCK_POS);
    private static final DataParameter<Integer> STATE =
        EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);

    public static final int STATE_FOLLOW = 0;
    public static final int STATE_GOING_HOME = 1;
    public static final int STATE_UNLOADING = 2;
    public static final int STATE_RETURNING = 3;
    public static final int STATE_STAYING = 4;

    private NonNullList<ItemStack> inventory = NonNullList.withSize(BASE_SLOTS, ItemStack.EMPTY);
    private NonNullList<String> filters = NonNullList.withSize(BASE_SLOTS, "");
    private NonNullList<String> protectedItems = NonNullList.create();
    private int unloadCooldown = 0;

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
        this.goalSelector.addGoal(0, new SwimGoal(this));
        this.goalSelector.addGoal(1, new FollowOwnerGoal(this, 1.35D, 6.0F, 2.0F, true));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomFlyingGoal(this, 0.9D));
        this.goalSelector.addGoal(3, new LookAtGoal(this, PlayerEntity.class, 8.0F));
        this.goalSelector.addGoal(4, new LookRandomlyGoal(this));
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

    // ---- Inventory model -------------------------------------------------

    public int getPodLevel() {
        return this.dataManager.get(POD_LEVEL);
    }

    public int getSlotCount() {
        return Math.min(MAX_SLOTS, BASE_SLOTS + getPodLevel() * 9);
    }

    public int getCapacityPerSlot() {
        return BASE_CAPACITY + getPodLevel() * 9;
    }

    public NonNullList<ItemStack> getInventory() {
        if (inventory.size() != getSlotCount()) {
            NonNullList<ItemStack> resized = NonNullList.withSize(getSlotCount(), ItemStack.EMPTY);
            for (int i = 0; i < Math.min(inventory.size(), resized.size()); i++) {
                resized.set(i, inventory.get(i));
            }
            inventory = resized;
        }
        if (filters.size() != getSlotCount()) {
            NonNullList<String> resizedFilters = NonNullList.withSize(getSlotCount(), "");
            for (int i = 0; i < Math.min(filters.size(), resizedFilters.size()); i++) {
                resizedFilters.set(i, filters.get(i));
            }
            filters = resizedFilters;
        }
        return inventory;
    }

    public void upgradePod() {
        if (getPodLevel() < 3) {
            this.dataManager.set(POD_LEVEL, getPodLevel() + 1);
            getInventory();
        }
    }

    public void setFilter(int slot, String filter) {
        if (slot >= 0 && slot < filters.size()) {
            filters.set(slot, filter == null ? "" : filter);
        }
    }

    public String getFilter(int slot) {
        return slot >= 0 && slot < filters.size() ? filters.get(slot) : "";
    }

    public void addProtectedItem(String itemId) {
        if (!protectedItems.contains(itemId)) {
            protectedItems.add(itemId);
        }
    }

    public boolean isProtected(ItemStack stack) {
        String id = stack.getItem().getRegistryName() == null ? ""
            : stack.getItem().getRegistryName().toString();
        return protectedItems.contains(id);
    }

    public int getStoredCount() {
        int total = 0;
        for (ItemStack stack : getInventory()) {
            total += stack.getCount();
        }
        return total;
    }

    /**
     * Inserts a stack, honouring slot filters and capacity limits.
     *
     * @return the remainder that did not fit
     */
    public ItemStack insert(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        String id = stack.getItem().getRegistryName() == null ? ""
            : stack.getItem().getRegistryName().toString();
        ItemStack remaining = stack.copy();
        NonNullList<ItemStack> inv = getInventory();
        for (int i = 0; i < inv.size() && !remaining.isEmpty(); i++) {
            String filter = getFilter(i);
            if (!filter.isEmpty() && !filter.equals(id)) {
                continue;
            }
            ItemStack existing = inv.get(i);
            if (!existing.isEmpty() && ItemStack.areItemsEqual(existing, remaining)
                && ItemStack.areItemStackTagsEqual(existing, remaining)) {
                int room = getCapacityPerSlot() - existing.getCount();
                int move = Math.min(room, remaining.getCount());
                if (move > 0) {
                    existing.grow(move);
                    remaining.shrink(move);
                }
            }
        }
        for (int i = 0; i < inv.size() && !remaining.isEmpty(); i++) {
            String filter = getFilter(i);
            if (!filter.isEmpty() && !filter.equals(id)) {
                continue;
            }
            if (inv.get(i).isEmpty()) {
                int move = Math.min(getCapacityPerSlot(), remaining.getCount());
                inv.set(i, remaining.split(move));
            }
        }
        this.dataManager.set(STORED_COUNT, getStoredCount());
        return remaining;
    }

    /** True when the companion can accept the whole stack. */
    public boolean canAccept(ItemStack stack) {
        if (stack.isEmpty()) return true;
        String id = stack.getItem().getRegistryName() == null ? ""
            : stack.getItem().getRegistryName().toString();
        int remaining = stack.getCount();
        NonNullList<ItemStack> inv = getInventory();
        for (int i = 0; i < inv.size() && remaining > 0; i++) {
            String filter = getFilter(i);
            if (!filter.isEmpty() && !filter.equals(id)) continue;
            ItemStack existing = inv.get(i);
            if (!existing.isEmpty() && ItemStack.areItemsEqual(existing, stack)
                && ItemStack.areItemStackTagsEqual(existing, stack)) {
                remaining -= Math.max(0, getCapacityPerSlot() - existing.getCount());
            }
        }
        for (int i = 0; i < inv.size() && remaining > 0; i++) {
            String filter = getFilter(i);
            if (!filter.isEmpty() && !filter.equals(id)) continue;
            if (inv.get(i).isEmpty()) remaining -= getCapacityPerSlot();
        }
        return remaining <= 0;
    }

    /** Drops anything the companion can no longer hold (e.g. after a pod downgrade). */
    private void spillOverflow() {
        NonNullList<ItemStack> inv = getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.get(i);
            if (!stack.isEmpty() && stack.getCount() > getCapacityPerSlot()) {
                ItemStack excess = stack.split(stack.getCount() - getCapacityPerSlot());
                if (!excess.isEmpty()) {
                    this.entityDropItem(excess);
                }
            }
        }
    }

    // ---- Interaction -----------------------------------------------------

    @Override
    public ActionResultType getEntityInteractionResult(PlayerEntity player, Hand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!this.isTamed()) {
            if (!held.isEmpty() && held.getItem() == MexItems.VAULT_CORE.get()) {
                if (!this.world.isRemote) {
                    this.setTamedBy(player);
                    this.setOwnerId(player.getUniqueID());
                    this.getNavigator().clearPath();
                    if (!player.abilities.isCreativeMode) {
                        held.shrink(1);
                    }
                    this.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0F, 1.6F);
                }
                return ActionResultType.SUCCESS;
            }
            return ActionResultType.PASS;
        }

        if (!this.isOwner(player)) {
            if (!this.world.isRemote) {
                player.sendMessage(new TranslationTextComponent("message.mex.vaultling.not_owner"), player.getUniqueID());
            }
            return ActionResultType.FAIL;
        }

        if (!held.isEmpty() && held.getItem() == MexItems.VAULT_CORE.get() && getPodLevel() < 3) {
            if (!this.world.isRemote) {
                upgradePod();
                if (!player.abilities.isCreativeMode) {
                    held.shrink(1);
                }
                this.playSound(SoundEvents.BLOCK_ANVIL_USE, 0.8F, 1.4F);
            }
            return ActionResultType.SUCCESS;
        }

        if (player.isSneaking()) {
            cycleState(player);
            return ActionResultType.SUCCESS;
        }

        if (!this.world.isRemote && player instanceof ServerPlayerEntity) {
            VaultlingOpenProvider.open((ServerPlayerEntity) player, this);
        }
        return ActionResultType.SUCCESS;
    }

    private void cycleState(PlayerEntity player) {
        int state = this.dataManager.get(STATE);
        if (state == STATE_FOLLOW) {
            this.dataManager.set(STATE, STATE_STAYING);
            this.getNavigator().clearPath();
            this.setHome(player.getPosition());
            player.sendMessage(new TranslationTextComponent("message.mex.vaultling.staying"), player.getUniqueID());
        } else if (state == STATE_STAYING) {
            this.dataManager.set(STATE, STATE_GOING_HOME);
            player.sendMessage(new TranslationTextComponent("message.mex.vaultling.going_home"), player.getUniqueID());
        } else {
            this.dataManager.set(STATE, STATE_FOLLOW);
            player.sendMessage(new TranslationTextComponent("message.mex.vaultling.following"), player.getUniqueID());
        }
        this.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING, 0.6F, 1.8F);
    }

    public void setHome(BlockPos pos) {
        this.dataManager.set(HOME, pos);
    }

    public BlockPos getHome() {
        return this.dataManager.get(HOME);
    }

    @Override
    public VaultlingEntity createChild(net.minecraft.world.server.ServerWorld world, AgeableEntity mate) {
        VaultlingEntity child = dev.almuddaththir.mex.registry.MexEntities.VAULTLING.get().create(world);
        if (child != null && this.isTamed() && this.getOwnerId() != null) {
            child.setOwnerId(this.getOwnerId());
        }
        return child;
    }

    @Override
    protected float getStandingEyeHeight(net.minecraft.entity.Pose pose, net.minecraft.entity.EntitySize size) {
        return this.getSize(pose).height * 0.62F;
    }

    @Override
    public boolean isOwner(LivingEntity entity) {
        if (!this.isTamed()) {
            return false;
        }
        UUID owner = this.getOwnerId();
        return owner != null && owner.equals(entity.getUniqueID());
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source == DamageSource.IN_WALL || super.isInvulnerableTo(source);
    }

    @Override
    public boolean canDespawn(double distance) {
        return false;
    }

    // ---- Update loop -----------------------------------------------------

    @Override
    public void livingTick() {
        super.livingTick();
        if (this.world.isRemote) {
            return;
        }
        int state = this.dataManager.get(STATE);
        if (this.ticksExisted % 10 == 0) {
            this.dataManager.set(STORED_COUNT, getStoredCount());
        }
        if (state != STATE_STAYING && (this.getNavigator().noPath() || this.ticksExisted % 40 == 0)) {
            LivingEntity owner = this.getOwner();
            if (state == STATE_FOLLOW && owner != null && this.getDistanceSq(owner) > 48.0D) {
                this.getNavigator().tryMoveToEntityLiving(owner, 1.3D);
            } else if ((state == STATE_GOING_HOME || state == STATE_RETURNING) && !getHome().equals(BlockPos.ZERO)) {
                if (this.getDistanceSq(getHome().getX() + 0.5D, getHome().getY() + 1.0D, getHome().getZ() + 0.5D) < 6.0D) {
                    if (state == STATE_GOING_HOME) {
                        this.dataManager.set(STATE, STATE_UNLOADING);
                        this.unloadCooldown = 20;
                    } else {
                        this.dataManager.set(STATE, STATE_FOLLOW);
                    }
                } else {
                    this.getNavigator().tryMoveToXYZ(getHome().getX() + 0.5D, getHome().getY() + 1.0D, getHome().getZ() + 0.5D, 1.2D);
                }
            }
        }
        if (state == STATE_UNLOADING) {
            if (--this.unloadCooldown <= 0) {
                this.unloadCooldown = 10;
                if (!this.unloadIntoNearbyInventory()) {
                    this.dataManager.set(STATE, STATE_RETURNING);
                }
            }
        }
        int actualStoredCount = getStoredCount();
        if (this.dataManager.get(STORED_COUNT) != actualStoredCount) {
            this.dataManager.set(STORED_COUNT, actualStoredCount);
        }
    }

    /**
     * Pushes items safely into nearby {@link IItemHandler} inventories.
     *
     * <p>Routes each stack into a nearby inventory that already contains that item first
     * (so sorted chests, Iron Chests, and Storage Drawers stay organised), then falls back
     * to any nearby inventory with room.</p>
     *
     * @return true while there is still something to unload and a target exists
     */
    public boolean unloadIntoNearbyInventory() {
        BlockPos home = getHome();
        if (home.equals(BlockPos.ZERO)) {
            return false;
        }
        java.util.List<IItemHandler> handlers = new java.util.ArrayList<>();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    TileEntity tile = this.world.getTileEntity(home.add(dx, dy, dz));
                    if (tile == null) {
                        continue;
                    }
                    LazyOptional<IItemHandler> cap = tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY);
                    IItemHandler handler = cap.orElse(null);
                    if (handler != null) {
                        handlers.add(handler);
                    }
                }
            }
        }
        if (handlers.isEmpty()) {
            return false;
        }
        boolean moved = false;
        NonNullList<ItemStack> inv = getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.get(i);
            if (stack.isEmpty() || isProtected(stack)) {
                continue;
            }
            // Pass 1: route to an inventory that already holds this item.
            IItemHandler target = null;
            for (IItemHandler handler : handlers) {
                if (containsMatchingItem(handler, stack)
                    && ItemHandlerHelper.insertItemStacked(handler, stack.copy(), true).getCount() < stack.getCount()) {
                    target = handler;
                    break;
                }
            }
            // Pass 2: fall back to any inventory that can accept it.
            if (target == null) {
                for (IItemHandler handler : handlers) {
                    if (ItemHandlerHelper.insertItemStacked(handler, stack.copy(), true).getCount() < stack.getCount()) {
                        target = handler;
                        break;
                    }
                }
            }
            if (target == null) {
                continue;
            }
            ItemStack left = ItemHandlerHelper.insertItemStacked(target, stack.copy(), false);
            if (left.getCount() < stack.getCount()) {
                inv.set(i, left.isEmpty() ? ItemStack.EMPTY : left);
                moved = true;
            }
        }
        return moved;
    }

    private static boolean containsMatchingItem(IItemHandler handler, ItemStack needle) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack existing = handler.getStackInSlot(slot);
            if (!existing.isEmpty() && ItemStack.areItemsEqual(existing, needle)) {
                return true;
            }
        }
        return false;
    }

    // ---- Persistence -----------------------------------------------------

    @Override
    public void writeAdditional(CompoundNBT compound) {
        super.writeAdditional(compound);
        NonNullList<ItemStack> inv = getInventory();
        ItemStackHelper.saveAllItems(compound, inv, true);
        compound.putInt("PodLevel", getPodLevel());
        compound.putInt("VaultSlots", inv.size());
        compound.putInt("VaultState", this.dataManager.get(STATE));
        compound.putInt("HomeX", getHome().getX());
        compound.putInt("HomeY", getHome().getY());
        compound.putInt("HomeZ", getHome().getZ());
        CompoundNBT filterTag = new CompoundNBT();
        for (int i = 0; i < filters.size(); i++) {
            if (!filters.get(i).isEmpty()) {
                filterTag.putString("S" + i, filters.get(i));
            }
        }
        compound.put("Filters", filterTag);
        CompoundNBT protectTag = new CompoundNBT();
        for (int i = 0; i < protectedItems.size(); i++) {
            protectTag.putString("I" + i, protectedItems.get(i));
        }
        compound.put("Protected", protectTag);
        compound.putInt("ProtectedCount", protectedItems.size());
    }

    @Override
    public void readAdditional(CompoundNBT compound) {
        super.readAdditional(compound);
        int slots = MathHelper.clamp(compound.getInt("VaultSlots"), BASE_SLOTS, MAX_SLOTS);
        this.dataManager.set(POD_LEVEL, MathHelper.clamp(compound.getInt("PodLevel"), 0, 3));
        NonNullList<ItemStack> inv = NonNullList.withSize(Math.max(slots, getSlotCount()), ItemStack.EMPTY);
        ItemStackHelper.loadAllItems(compound, inv);
        inventory = NonNullList.withSize(getSlotCount(), ItemStack.EMPTY);
        for (int i = 0; i < Math.min(inv.size(), inventory.size()); i++) {
            inventory.set(i, inv.get(i));
        }
        this.dataManager.set(STATE, compound.getInt("VaultState"));
        this.dataManager.set(HOME, new BlockPos(compound.getInt("HomeX"), compound.getInt("HomeY"),
            compound.getInt("HomeZ")));
        filters = NonNullList.withSize(getSlotCount(), "");
        CompoundNBT filterTag = compound.getCompound("Filters");
        for (String key : filterTag.keySet()) {
            if (key.startsWith("S")) {
                int index = Integer.parseInt(key.substring(1));
                if (index >= 0 && index < filters.size()) {
                    filters.set(index, filterTag.getString(key));
                }
            }
        }
        protectedItems = NonNullList.create();
        CompoundNBT protectTag = compound.getCompound("Protected");
        for (String key : protectTag.keySet()) {
            protectedItems.add(protectTag.getString(key));
        }
        spillOverflow();
    }

    /**
     * Vanilla calls this exactly once, from the death update, so this is the single place
     * the companion's storage is dropped. Each slot is cleared as it is spilled so nothing
     * can ever be dropped twice.
     */
    @Override
    protected void dropInventory() {
        super.dropInventory();
        NonNullList<ItemStack> inv = getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.get(i);
            if (!stack.isEmpty()) {
                this.entityDropItem(stack);
                inv.set(i, ItemStack.EMPTY);
            }
        }
        this.dataManager.set(STORED_COUNT, 0);
    }

    @Override
    protected void updateFallState(double y, boolean onGroundIn, BlockState state, BlockPos pos) {
        // Vaultlings float; they never take fall damage.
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
    protected int calculateFallDamage(float distance, float damageMultiplier) {
        return 0;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Convenience for tools aiming to open the companion remotely. */
    public static boolean canOpen(PlayerEntity player, VaultlingEntity vaultling) {
        return vaultling.isTamed() && vaultling.isOwner(player);
    }

    public void absorbNearbyDrops(PlayerEntity owner, double radius) {
        if (this.world.isRemote) {
            return;
        }
        for (ItemEntity item : this.world.getEntitiesWithinAABB(ItemEntity.class,
            this.getBoundingBox().grow(radius))) {
            if (item.isAlive() && item.getItem().getItem().getRegistryName() != null) {
                ItemStack remainder = insert(item.getItem());
                if (remainder.getCount() != item.getItem().getCount()) {
                    if (remainder.isEmpty()) {
                        item.remove();
                    } else {
                        item.setItem(remainder);
                    }
                }
            }
        }
    }

}
