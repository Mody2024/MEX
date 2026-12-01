package dev.almuddaththir.mex.client.screen;

import dev.almuddaththir.mex.container.ProcessorContainer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** GUI for the MEX processor machine. */
public class ProcessorScreen extends MachineScreenBase<ProcessorContainer> {
    public ProcessorScreen(ProcessorContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.processor"));
    }
}
