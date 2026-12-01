package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.AlloyContainer;
import dev.almuddaththir.mex.registry.MexTileEntities;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Advanced Alloy Smelter: a real MEX processing machine. */
public final class TileAlloy extends TileMachineBase {
    public TileAlloy() {
        super(MexTileEntities.ALLOY.get(), 5);
        heat.setMaxHeat(1800);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.ALLOY;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.alloy");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new AlloyContainer(windowId, inventory, this);
    }

    @Override
    protected int getOutputSlot() {
        return 3;
    }

    @Override
    protected int getInputSlotCount() {
        return 3;
    }

    @Override
    protected int getHeatPerTick() {
        return 9;
    }

    @Override
    protected boolean hasFuel() {
        return !items.get(4).isEmpty()
            && (items.get(4).getItem() == Items.COAL
                || items.get(4).getItem() == Items.CHARCOAL
                || items.get(4).getItem() == Items.BLAZE_POWDER
                || items.get(4).getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get());
    }

    @Override
    protected void burnFuel() {
        ItemStack fuelStack = items.get(4);
        fuelStack.shrink(1);
        if (fuelStack.getCount() <= 0) {
            items.set(4, ItemStack.EMPTY);
        }
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot == 4) {
            return stack.getItem() == Items.COAL || stack.getItem() == Items.CHARCOAL
                || stack.getItem() == Items.BLAZE_POWDER
                || stack.getItem() == dev.almuddaththir.mex.registry.MexItems.COKE.get();
        }
        return slot < 3;
    }
}
