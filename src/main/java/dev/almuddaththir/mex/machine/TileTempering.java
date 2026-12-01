package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.TemperingContainer;
import dev.almuddaththir.mex.registry.MexTiles;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Tempering Furnace: a real MEX processing machine. */
public final class TileTempering extends TileMachineBase {
    public TileTempering() {
        super(MexTiles.TEMPERING.get(), 3);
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
        return 1;
    }

    @Override
    protected int getInputSlotCount() {
        return 1;
    }

    @Override
    protected int getHeatPerTick() {
        return 8;
    }

    /** Tempering starts from the item's current quality, so repeats build on it. */
    @Override
    protected int getBaseQuality() {
        ItemStack input = items.isEmpty() ? ItemStack.EMPTY : items.get(0);
        if (input.isEmpty() || !input.hasTag() || !input.getTag().contains("MexQuality")) {
            return 40;
        }
        return input.getTag().getInt("MexQuality");
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot == 2) {
            return stack.getItem() == Items.COAL || stack.getItem() == Items.CHARCOAL
                || stack.getItem() == Items.BLAZE_POWDER
                || stack.getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get();
        }
        return slot < 1;
    }
    /** Solid fuel slot; the shared base class handles burn ticks and module economy. */
    @Override
    protected int fuelSlot() {
        return 2;
    }

}
