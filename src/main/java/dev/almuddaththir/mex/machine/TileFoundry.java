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

    private boolean isFuel(ItemStack stack) {
        return TileMachineBase.isFuelItem(stack);
    }



    // Fuel economy comes from the base class: every fitted module's fuel factor multiplies.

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
    /** Solid fuel slot; the shared base class handles burn ticks and module economy. */
    @Override
    protected int fuelSlot() {
        return 3;
    }

}
