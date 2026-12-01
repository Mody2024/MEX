package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.RuneContainer;
import dev.almuddaththir.mex.registry.MexTiles;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Rune Engraver: a real MEX processing machine. */
public final class TileRune extends TileMachineBase {
    public TileRune() {
        super(MexTiles.RUNE.get(), 4);
        heat.setMaxHeat(900);
    }

    @Override
    public String getMachineId() {
        return MachineRecipes.RUNE;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.rune");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new RuneContainer(windowId, inventory, this);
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
        return 4;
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
    /** Solid fuel slot; the shared base class handles burn ticks and module economy. */
    @Override
    protected int fuelSlot() {
        return 3;
    }

}
