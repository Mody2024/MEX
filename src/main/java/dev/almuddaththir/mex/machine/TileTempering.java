package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.TemperingContainer;
import dev.almuddaththir.mex.item.MexMeleeWeaponItem;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.registry.MexItems;
import dev.almuddaththir.mex.registry.MexTiles;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import dev.almuddaththir.mex.weapon.WeaponUpgrade;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Tempering Furnace: overheats a finished MEX weapon onto a better material tier.
 *
 * <p>Slot layout: 0 weapon, 1 catalyst (the target tier's metal), 2 fuel, 3 output.</p>
 *
 * <p>The overhaul is a real re-forge: the weapon keeps its enchantments, name, lore, quality,
 * family and current wear, and gains the tier's damage and durability. It can only move
 * upwards ({@link WeaponUpgrade#isUpgrade}) and only three times, so it is an alternative
 * progression route rather than a way to launder a wooden spear into netherite. Every
 * refusal is explained in the GUI and chat; nothing is consumed on a refusal.</p>
 */
public final class TileTempering extends TileMachineBase {
    public static final int SLOT_WEAPON = 0;
    public static final int SLOT_CATALYST = 1;
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_OUTPUT = 3;
    private static final int TEMPER_TICKS = 160;

    public TileTempering() {
        super(MexTiles.TEMPERING.get(), 4);
        heat.setMaxHeat(1600);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.TEMPERING;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.tempering");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new TemperingContainer(windowId, inventory, this);
    }

    @Override
    protected int getOutputSlot() {
        return SLOT_OUTPUT;
    }

    @Override
    protected int getInputSlotCount() {
        return 2;
    }

    @Override
    protected int getHeatPerTick() {
        return 10;
    }

    @Override
    protected int getCoolPerTick() {
        return 4;
    }

    @Override
    protected int getBaseQuality() {
        return 0;
    }

    @Override
    protected boolean hasFuel() {
        return isFuel(items.get(SLOT_FUEL));
    }

    private static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() == Items.COAL
            || stack.getItem() == Items.CHARCOAL
            || stack.getItem() == Items.BLAZE_POWDER
            || stack.getItem() == MexItems.COKE.get());
    }

    @Override
    protected void burnFuel() {
        ItemStack fuelStack = items.get(SLOT_FUEL);
        fuelStack.shrink(1);
        if (fuelStack.getCount() <= 0) {
            items.set(SLOT_FUEL, ItemStack.EMPTY);
        }
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        switch (slot) {
            case SLOT_WEAPON:
                return stack.getItem() instanceof MexMeleeWeaponItem;
            case SLOT_CATALYST:
                return catalystMaterial(stack) != null;
            case SLOT_FUEL:
                return isFuel(stack);
            default:
                return false;
        }
    }

    /** The material a catalyst stack represents, or null if it is not a tier metal. */
    public static MexMaterial catalystMaterial(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        net.minecraft.util.ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        for (MexMaterial material : MexItems.CRAFTABLE_MATERIALS) {
            if (material.getId().equals(id.getPath())) {
                return material;
            }
        }
        // Vanilla ingots are named differently from MEX's material ids.
        if (stack.getItem() == Items.IRON_INGOT) {
            return MexMaterial.IRON;
        }
        if (stack.getItem() == Items.GOLD_INGOT) {
            return MexMaterial.GOLD;
        }
        if (stack.getItem() == Items.DIAMOND) {
            return MexMaterial.DIAMOND;
        }
        if (stack.getItem() == Items.NETHERITE_INGOT) {
            return MexMaterial.NETHERITE;
        }
        return null;
    }

    /** Null when the current inputs would produce a valid upgrade, else a refusal key. */
    public String refusalKey() {
        ItemStack weapon = items.get(SLOT_WEAPON);
        if (!(weapon.getItem() instanceof MexMeleeWeaponItem)) {
            return "message.mex.tempered.no_weapon";
        }
        MexMaterial target = catalystMaterial(items.get(SLOT_CATALYST));
        if (target == null) {
            return "message.mex.tempered.no_catalyst";
        }
        if (!WeaponUpgrade.isUpgrade(WeaponUpgrade.materialOf(weapon), target)) {
            return "message.mex.tempered.not_upgrade";
        }
        if (WeaponUpgrade.levelOf(weapon) >= WeaponUpgrade.MAX_LEVEL) {
            return "message.mex.tempered.max_level";
        }
        if (!WeaponUpgrade.canReachWeapon(WeaponUpgrade.familyOf(weapon), target)) {
            return "message.mex.tempered.unavailable";
        }
        return null;
    }

    @Override
    public boolean canProcess() {
        return refusalKey() == null && hasOutputSpace()
            && heat.band() >= MachineHeat.HOT;
    }

    private boolean hasOutputSpace() {
        ItemStack out = items.get(SLOT_OUTPUT);
        return out.isEmpty() || (out.getItem() == items.get(SLOT_WEAPON).getItem()
            && out.getCount() < out.getMaxStackSize());
    }

    /** Temperature is a real requirement here, not decoration: a cold furnace does nothing. */
    @Override
    protected void tick() {
        if (world == null || world.isRemote) {
            return;
        }
        tickHeat();
        if (canProcess()) {
            totalProgress = TEMPER_TICKS;
            progress += Math.max(1, Math.round((1.0F + heat.progressMultiplier()) * upgradeSpeedFactor()));
            if (progress >= totalProgress) {
                progress = 0;
                temper();
            }
        } else if (progress > 0) {
            progress = Math.max(0, progress - 2);
        }
        if (world.getGameTime() % 20L == 0L) {
            markDirty();
            spawnWorkingParticles();
        }
    }

    private void temper() {
        ItemStack weapon = items.get(SLOT_WEAPON);
        MexMaterial target = catalystMaterial(items.get(SLOT_CATALYST));
        WeaponFamily family = WeaponUpgrade.familyOf(weapon);
        if (target == null || family == null) {
            return;
        }
        net.minecraft.item.Item upgraded = weaponFor(family, target);
        if (upgraded == null) {
            return;
        }
        WeaponStats stats = WeaponStats.compute(family, target, 1.0F);
        ItemStack upgradedStack = weapon.copy();
        String refusal = WeaponUpgrade.apply(upgradedStack, upgraded, stats, target, null);
        if (refusal != null) {
            return;
        }
        items.set(SLOT_OUTPUT, upgradedStack);
        capabilityHandler.setStackInSlot(SLOT_OUTPUT, upgradedStack);
        items.set(SLOT_WEAPON, ItemStack.EMPTY);
        capabilityHandler.setStackInSlot(SLOT_WEAPON, ItemStack.EMPTY);
        ItemStack catalyst = items.get(SLOT_CATALYST);
        catalyst.shrink(1);
        if (catalyst.getCount() <= 0) {
            items.set(SLOT_CATALYST, ItemStack.EMPTY);
            capabilityHandler.setStackInSlot(SLOT_CATALYST, ItemStack.EMPTY);
        }
        creditNearbyPlayer();
        if (world != null) {
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS,
                0.9F, 0.7F);
            world.playSound(null, pos, SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.BLOCKS,
                0.6F, 1.4F);
        }
        markDirty();
    }

    private static net.minecraft.item.Item weaponFor(WeaponFamily family, MexMaterial material) {
        net.minecraftforge.fml.RegistryObject<net.minecraft.item.Item> object =
            MexItems.weapon(family, material);
        return object != null && object.isPresent() ? object.get() : null;
    }


    /** Feedback for a refused tempering attempt, sent to the nearest player on GUI close. */
    public void reportRefusal(PlayerEntity player) {
        String key = refusalKey();
        if (key != null && player != null) {
            player.sendMessage(new TranslationTextComponent(key), player.getUniqueID());
        }
    }
}
