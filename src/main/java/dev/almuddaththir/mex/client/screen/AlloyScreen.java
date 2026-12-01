package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.AlloyContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX alloy machine. */
public class AlloyScreen extends MachineScreenBase<AlloyContainer> {
    public AlloyScreen(AlloyContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.alloy"));
    }
}
