package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.FoundryContainer;
import dev.almuddaththir.mex.registry.MexTiles;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Weapon Foundry: smelts raw ore into ingots and casts weapon heads. */
public final class TileFoundry extends TileMachineBase {
    public TileFoundry() {
        super(MexTiles.FOUNDRY.get(), 4);
        heat.setMaxHeat(1400);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.FOUNDRY;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.foundry");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new FoundryContainer(windowId, inventory, this);
    }

    @Override
    protected int getOutputSlot() {
        return 2;
    }

    @Override
    protected int getInputSlotCount() {
        return 2;
    }

    @Override
    protected boolean isCatalystSlot(int slot) {
        return slot == 1;
    }

    @Override
    protected boolean hasFuel() {
        return !items.get(3).isEmpty() && isFuel(items.get(3));
    }

    private boolean isFuel(ItemStack stack) {
        return stack.getItem() == Items.COAL || stack.getItem() == Items.CHARCOAL
            || stack.getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get()
            || stack.getItem() == Items.BLAZE_POWDER;
    }

    /** Counts down fuel ticks; the efficiency core stretches each unit of fuel further. */
    private int fuelTicksRemaining;

    @Override
    protected void burnFuel() {
        if (fuelTicksRemaining > 0) {
            fuelTicksRemaining--;
            return;
        }
        ItemStack fuelStack = items.get(3);
        if (fuelStack.isEmpty()) {
            return;
        }
        fuelTicksRemaining = Math.max(1, Math.round(baseFuelTicks(fuelStack) * fuelFactor()));
        fuelStack.shrink(1);
        if (fuelStack.getCount() <= 0) {
            items.set(3, ItemStack.EMPTY);
        }
    }

    private int baseFuelTicks(ItemStack stack) {
        if (stack.getItem() == Items.BLAZE_POWDER) {
            return 80;
        }
        if (stack.getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get()) {
            return 60;
        }
        return 40;
    }

    private float fuelFactor() {
        MachineUpgrade upgrade = getUpgrade();
        return upgrade == null ? 1.0F : upgrade.getFuelFactor();
    }

    @Override
    protected int getHeatPerTick() {
        return 10;
    }

    @Override
    protected int getBaseQuality() {
        return 50;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot == 3) {
            return isFuel(stack);
        }
        return slot < 2;
    }
}
