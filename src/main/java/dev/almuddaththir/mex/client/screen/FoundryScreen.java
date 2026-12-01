package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.FoundryContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX foundry machine. */
public class FoundryScreen extends MachineScreenBase<FoundryContainer> {
    public FoundryScreen(FoundryContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.foundry"));
    }
}
