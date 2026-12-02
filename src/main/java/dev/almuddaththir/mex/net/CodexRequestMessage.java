package dev.almuddaththir.mex.net;

import java.util.function.Supplier;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

/**
 * Client -> server request for a fresh Codex snapshot, sent when the book opens.
 *
 * <p>A request carries no data, so there is nothing for a client to forge; the server
 * only ever answers with that player's own progress.</p>
 */
public final class CodexRequestMessage {
    public CodexRequestMessage() {
    }

    public static void encode(CodexRequestMessage message, PacketBuffer buffer) {
    }

    public static CodexRequestMessage decode(PacketBuffer buffer) {
        return new CodexRequestMessage();
    }

    public static void handle(CodexRequestMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> MexNetwork.sendCodexSync(ctx.getSender()));
        ctx.setPacketHandled(true);
    }
}
