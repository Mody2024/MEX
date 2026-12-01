package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.TemperingContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX tempering machine. */
public class TemperingScreen extends MachineScreenBase<TemperingContainer> {
    public TemperingScreen(TemperingContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.tempering"));
    }
}
