package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.client.codex.CodexClientState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

/**
 * Server -> client Codex progress snapshot.
 *
 * <p>Codex progress lives in the server player's persistent NBT, which never reaches
 * the client. Without this message the Codex screen would always render every entry
 * locked and show 0%. Sent on login, on every unlock, and whenever the screen opens.</p>
 */
public final class CodexSyncMessage {
    private final Set<String> unlocked;
    private final int total;

    public CodexSyncMessage(Collection<String> unlocked, int total) {
        this.unlocked = new LinkedHashSet<>(unlocked);
        this.total = total;
    }

    public Set<String> getUnlocked() {
        return unlocked;
    }

    public int getTotal() {
        return total;
    }

    public static void encode(CodexSyncMessage message, PacketBuffer buffer) {
        buffer.writeVarInt(message.total);
        buffer.writeVarInt(message.unlocked.size());
        for (String id : message.unlocked) {
            buffer.writeString(id, 96);
        }
    }

    public static CodexSyncMessage decode(PacketBuffer buffer) {
        int total = buffer.readVarInt();
        int count = buffer.readVarInt();
        List<String> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ids.add(buffer.readString(96));
        }
        return new CodexSyncMessage(ids, total);
    }

    public static void handle(CodexSyncMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
            () -> () -> CodexClientState.apply(message.unlocked, message.total)));
        ctx.setPacketHandled(true);
    }
}
