package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.GrinderContainer;
import dev.almuddaththir.mex.registry.MexTileEntities;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Precision Grinder: a real MEX processing machine. */
public final class TileGrinder extends TileMachineBase {
    public TileGrinder() {
        super(MexTileEntities.GRINDER.get(), 4);
        heat.setMaxHeat(300);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.GRINDER;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.grinder");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new GrinderContainer(windowId, inventory, this);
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
        return 0;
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
