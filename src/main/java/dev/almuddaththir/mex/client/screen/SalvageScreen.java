package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.SalvageContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX salvage machine. */
public class SalvageScreen extends MachineScreenBase<SalvageContainer> {
    public SalvageScreen(SalvageContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.salvage"));
    }
}
