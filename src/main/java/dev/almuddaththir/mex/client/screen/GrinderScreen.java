package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.GrinderContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX grinder machine. */
public class GrinderScreen extends MachineScreenBase<GrinderContainer> {
    public GrinderScreen(GrinderContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.grinder"));
    }
}
