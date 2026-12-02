package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import java.util.function.Supplier;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

/**
 * Server to client snapshot of a Vaultling's management state.
 *
 * <p>The container only syncs item stacks, so the screen needs this for pod level, filter
 * and protection rules. It is sent when the GUI opens and after every command, which keeps
 * the panel truthful without trusting the client with any authority.</p>
 */
public final class VaultlingSyncMessage {
    private final int entityId;
    private final int podLevel;
    private final int capacity;
    private final int stored;
    private final String[] filters;
    private final String[] protectedItems;

    public VaultlingSyncMessage(VaultlingEntity vaultling) {
        this.entityId = vaultling.getEntityId();
        this.podLevel = vaultling.getPodLevel();
        this.capacity = vaultling.getCapacityPerSlot();
        this.stored = vaultling.getStoredCount();
        int slots = vaultling.getSlotCount();
        this.filters = new String[slots];
        for (int i = 0; i < slots; i++) {
            this.filters[i] = vaultling.getFilter(i);
        }
        this.protectedItems = vaultling.getProtectedItems().toArray(new String[0]);
    }

    private VaultlingSyncMessage(int entityId, int podLevel, int capacity, int stored,
                                 String[] filters, String[] protectedItems) {
        this.entityId = entityId;
        this.podLevel = podLevel;
        this.capacity = capacity;
        this.stored = stored;
        this.filters = filters;
        this.protectedItems = protectedItems;
    }

    public int getEntityId() {
        return entityId;
    }

    public int getPodLevel() {
        return podLevel;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getStored() {
        return stored;
    }

    public String[] getFilters() {
        return filters;
    }

    public String[] getProtectedItems() {
        return protectedItems;
    }

    public static void encode(VaultlingSyncMessage message, PacketBuffer buffer) {
        buffer.writeVarInt(message.entityId);
        buffer.writeVarInt(message.podLevel);
        buffer.writeVarInt(message.capacity);
        buffer.writeVarInt(message.stored);
        buffer.writeVarInt(message.filters.length);
        for (String filter : message.filters) {
            buffer.writeString(filter == null ? "" : filter);
        }
        buffer.writeVarInt(message.protectedItems.length);
        for (String id : message.protectedItems) {
            buffer.writeString(id);
        }
    }

    public static VaultlingSyncMessage decode(PacketBuffer buffer) {
        int entityId = buffer.readVarInt();
        int podLevel = buffer.readVarInt();
        int capacity = buffer.readVarInt();
        int stored = buffer.readVarInt();
        int filterCount = buffer.readVarInt();
        String[] filters = new String[filterCount];
        for (int i = 0; i < filterCount; i++) {
            filters[i] = buffer.readString(32767);
        }
        int protectedCount = buffer.readVarInt();
        String[] protectedItems = new String[protectedCount];
        for (int i = 0; i < protectedCount; i++) {
            protectedItems[i] = buffer.readString(32767);
        }
        return new VaultlingSyncMessage(entityId, podLevel, capacity, stored, filters, protectedItems);
    }

    public static void handle(VaultlingSyncMessage message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> dev.almuddaththir.mex.client.ClientVaultlingState.accept(message));
        context.setPacketHandled(true);
    }
}
