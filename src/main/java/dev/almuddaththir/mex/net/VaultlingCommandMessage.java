package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import java.util.function.Supplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

/** Server-validated commands from the owner's Vaultling control panel. */
public final class VaultlingCommandMessage {
    public static final int FOLLOW = 0;
    public static final int STAY = 1;
    public static final int HOME = 2;
    private final int entityId;
    private final int action;

    public VaultlingCommandMessage(int entityId, int action) {
        this.entityId = entityId;
        this.action = action;
    }

    public static void encode(VaultlingCommandMessage message, PacketBuffer buffer) {
        buffer.writeVarInt(message.entityId);
        buffer.writeByte(message.action);
    }

    public static VaultlingCommandMessage decode(PacketBuffer buffer) {
        return new VaultlingCommandMessage(buffer.readVarInt(), buffer.readByte());
    }

    public static void handle(VaultlingCommandMessage message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayerEntity player = context.getSender();
            if (player == null) return;
            Entity entity = player.world.getEntityByID(message.entityId);
            if (!(entity instanceof VaultlingEntity)) return;
            VaultlingEntity vaultling = (VaultlingEntity) entity;
            if (!vaultling.isAlive() || !vaultling.isOwner(player)
                || player.getDistanceSq(vaultling) > 64.0D) return;
            if (message.action == FOLLOW) vaultling.commandFollow();
            else if (message.action == STAY) vaultling.commandStay();
            else if (message.action == HOME) vaultling.commandReturnHome();
        });
        context.setPacketHandled(true);
    }
}
