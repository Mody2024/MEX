package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.SalvageContainer;
import dev.almuddaththir.mex.registry.MexTileEntities;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Salvage Station: a real MEX processing machine. */
public final class TileSalvage extends TileMachineBase {
    public TileSalvage() {
        super(MexTileEntities.SALVAGE.get(), 3);
        heat.setMaxHeat(200);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.SALVAGE;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.salvage");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new SalvageContainer(windowId, inventory, this);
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
        return 0;
    }

    @Override
    protected boolean hasFuel() {
        return !items.get(2).isEmpty()
            && (items.get(2).getItem() == Items.COAL
                || items.get(2).getItem() == Items.CHARCOAL
                || items.get(2).getItem() == Items.BLAZE_POWDER
                || items.get(2).getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get());
    }

    @Override
    protected void burnFuel() {
        ItemStack fuelStack = items.get(2);
        fuelStack.shrink(1);
        if (fuelStack.getCount() <= 0) {
            items.set(2, ItemStack.EMPTY);
        }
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
}
