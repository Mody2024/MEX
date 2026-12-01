package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.RuneContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX rune machine. */
public class RuneScreen extends MachineScreenBase<RuneContainer> {
    public RuneScreen(RuneContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.rune"));
    }
}
