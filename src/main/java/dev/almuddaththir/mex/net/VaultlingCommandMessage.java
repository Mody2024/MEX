package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import java.util.function.Supplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.fml.network.NetworkEvent;

/**
 * Server-validated commands from the owner's Vaultling control panel.
 *
 * <p>Every action is re-checked server-side: ownership, liveness, distance and the vault's
 * own slot rules. The client only ever requests; it never sends item stacks.</p>
 */
public final class VaultlingCommandMessage {
    public static final int FOLLOW = 0;
    public static final int STAY = 1;
    public static final int HOME = 2;
    public static final int DEPOSIT_NOW = 3;
    public static final int COLLECT_NOW = 4;
    /** Marks the item in the selected vault slot protected. */
    public static final int PROTECT_SLOT = 5;
    /** Copies the item in the selected vault slot into that slot's filter. */
    public static final int FILTER_SLOT = 6;
    /** Clears the filter of the selected vault slot. */
    public static final int CLEAR_FILTER = 7;
    /** Unprotects the selected item type. */
    public static final int UNPROTECT_SLOT = 8;
    /** Merges and sorts the whole vault. */
    public static final int SORT = 9;

    private static final double MAX_DISTANCE_SQ = 64.0D;

    private final int entityId;
    private final int action;
    private final int slot;

    public VaultlingCommandMessage(int entityId, int action) {
        this(entityId, action, -1);
    }

    public VaultlingCommandMessage(int entityId, int action, int slot) {
        this.entityId = entityId;
        this.action = action;
        this.slot = slot;
    }

    public int getAction() {
        return action;
    }

    public static void encode(VaultlingCommandMessage message, PacketBuffer buffer) {
        buffer.writeVarInt(message.entityId);
        buffer.writeByte(message.action);
        buffer.writeVarInt(message.slot + 1);
    }

    public static VaultlingCommandMessage decode(PacketBuffer buffer) {
        return new VaultlingCommandMessage(buffer.readVarInt(), buffer.readByte(),
            buffer.readVarInt() - 1);
    }

    public static void handle(VaultlingCommandMessage message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayerEntity player = context.getSender();
            if (player == null) {
                return;
            }
            Entity entity = player.world.getEntityByID(message.entityId);
            if (!(entity instanceof VaultlingEntity)) {
                return;
            }
            VaultlingEntity vaultling = (VaultlingEntity) entity;
            if (!vaultling.isAlive() || !vaultling.isOwner(player)
                    || player.getDistanceSq(vaultling) > MAX_DISTANCE_SQ) {
                return;
            }
            switch (message.action) {
                case FOLLOW: vaultling.commandFollow(); break;
                case STAY: vaultling.commandStay(); break;
                case HOME: vaultling.commandReturnHome(); break;
                case DEPOSIT_NOW:
                    if (!vaultling.commandDepositNow()) {
                        player.sendStatusMessage(new TranslationTextComponent(
                            "message.mex.vaultling.deposit_unavailable"), true);
                    } else {
                        // It has to walk home first; the deposit itself reports when it lands
                        // so the player is not told "deposited" before anything moved.
                        player.sendStatusMessage(new TranslationTextComponent(
                            "message.mex.vaultling.deposit_started"), true);
                    }
                    break;
                case COLLECT_NOW: {
                    int moved = vaultling.commandCollectNow(player, 6.0D);
                    player.sendStatusMessage(new TranslationTextComponent(
                        "message.mex.vaultling.collected", moved), true);
                    break;
                }
                case PROTECT_SLOT: {
                    ItemStack stack = vaultling.getSlotStack(message.slot);
                    if (!stack.isEmpty()) {
                        vaultling.addProtectedItem(VaultlingEntity.idOf(stack));
                    }
                    break;
                }
                case UNPROTECT_SLOT: {
                    ItemStack stack = vaultling.getSlotStack(message.slot);
                    if (!stack.isEmpty()) {
                        vaultling.removeProtectedItem(VaultlingEntity.idOf(stack));
                    }
                    break;
                }
                case FILTER_SLOT: {
                    ItemStack stack = vaultling.getSlotStack(message.slot);
                    if (!stack.isEmpty()) {
                        vaultling.setFilter(message.slot, VaultlingEntity.idOf(stack));
                    }
                    break;
                }
                case CLEAR_FILTER: vaultling.setFilter(message.slot, ""); break;
                case SORT:
                    if (!vaultling.sortVault()) {
                        player.sendStatusMessage(new TranslationTextComponent(
                            "message.mex.vaultling.sort_no_change"), true);
                    }
                    break;
                default: break;
            }
            vaultling.onVaultContentsChanged();
            MexNetwork.sendVaultlingSync(player, vaultling);
        });
        context.setPacketHandled(true);
    }
}
