package dev.almuddaththir.mex.client.codex;

import net.minecraft.client.Minecraft;

/** Small indirection so the common package never references client classes directly. */
public final class CodexScreenOpener {
    private CodexScreenOpener() {
    }

    public static void open() {
        Minecraft.getInstance().displayGuiScreen(new CodexScreen());
    }
}
