package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.codex.CodexEntry;
import dev.almuddaththir.mex.codex.CodexRegistry;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

/** Server -> client notification that a Codex entry was discovered. */
public final class CodexUnlockMessage {
    private final String entryId;

    public CodexUnlockMessage(String entryId) {
        this.entryId = entryId;
    }

    public static void encode(CodexUnlockMessage message, PacketBuffer buffer) {
        buffer.writeString(message.entryId);
    }

    public static CodexUnlockMessage decode(PacketBuffer buffer) {
        return new CodexUnlockMessage(buffer.readString(64));
    }

    public static void handle(CodexUnlockMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
            () -> () -> announce(message.entryId)));
        ctx.setPacketHandled(true);
    }

    private static void announce(String entryId) {
        CodexEntry entry = CodexRegistry.get(entryId);
        if (entry == null) {
            return;
        }
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.sendStatusMessage(
                new TranslationTextComponent("message.mex.codex.unlocked", entry.getTitle())
                    .mergeStyle(TextFormatting.AQUA), true);
        }
    }
}
