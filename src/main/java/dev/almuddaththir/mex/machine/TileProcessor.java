package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.ProcessorContainer;
import dev.almuddaththir.mex.registry.MexTileEntities;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Material Processor: a real MEX processing machine. */
public final class TileProcessor extends TileMachineBase {
    public TileProcessor() {
        super(MexTileEntities.PROCESSOR.get(), 4);
        heat.setMaxHeat(800);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.PROCESSOR;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.processor");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new ProcessorContainer(windowId, inventory, this);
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
    protected int getHeatPerTick() {
        return 5;
    }

    @Override
    protected boolean hasFuel() {
        return !items.get(3).isEmpty()
            && (items.get(3).getItem() == Items.COAL
                || items.get(3).getItem() == Items.CHARCOAL
                || items.get(3).getItem() == Items.BLAZE_POWDER
                || items.get(3).getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get());
    }

    @Override
    protected void burnFuel() {
        ItemStack fuelStack = items.get(3);
        fuelStack.shrink(1);
        if (fuelStack.getCount() <= 0) {
            items.set(3, ItemStack.EMPTY);
        }
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot == 3) {
            return stack.getItem() == Items.COAL || stack.getItem() == Items.CHARCOAL
                || stack.getItem() == Items.BLAZE_POWDER
                || stack.getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get();
        }
        return slot < 2;
    }
}
