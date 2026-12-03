package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.Mex;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/**
 * MEX's network channel.
 *
 * <p>Only two message types are needed because the mod deliberately keeps gameplay
 * server-authoritative: the client never asks the server to apply damage or move items.
 * The server pushes Codex unlock notifications and machine stat updates instead.</p>
 */
public final class MexNetwork {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Mex.MOD_ID, "main"),
        () -> VERSION,
        NetworkRegistry.acceptMissingOr(VERSION::equals),
        NetworkRegistry.acceptMissingOr(VERSION::equals));

    private static int nextId = 0;

    public static void register() {
        CHANNEL.registerMessage(nextId++, CodexUnlockMessage.class,
            CodexUnlockMessage::encode, CodexUnlockMessage::decode, CodexUnlockMessage::handle);
        CHANNEL.registerMessage(nextId++, MachineActionMessage.class,
            MachineActionMessage::encode, MachineActionMessage::decode, MachineActionMessage::handle);
        CHANNEL.registerMessage(nextId++, VaultlingCommandMessage.class,
            VaultlingCommandMessage::encode, VaultlingCommandMessage::decode, VaultlingCommandMessage::handle);
        CHANNEL.registerMessage(nextId++, CodexSyncMessage.class,
            CodexSyncMessage::encode, CodexSyncMessage::decode, CodexSyncMessage::handle);
        CHANNEL.registerMessage(nextId++, CodexRequestMessage.class,
            CodexRequestMessage::encode, CodexRequestMessage::decode, CodexRequestMessage::handle);
        CHANNEL.registerMessage(nextId++, VaultlingSyncMessage.class,
            VaultlingSyncMessage::encode, VaultlingSyncMessage::decode, VaultlingSyncMessage::handle);
    }

    public static void sendCodexUnlock(net.minecraft.entity.player.ServerPlayerEntity player,
                                       String entryId) {
        if (CHANNEL.isRemotePresent(player.connection.getNetworkManager())) {
            CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new CodexUnlockMessage(entryId));
        }
    }

    /**
     * Pushes the player's full Codex unlock set to their client. Call after any unlock
     * and when the book is opened; the client keeps no authoritative copy.
     */
    public static void sendCodexSync(net.minecraft.entity.player.ServerPlayerEntity player) {
        if (player == null || player.connection == null
            || !CHANNEL.isRemotePresent(player.connection.getNetworkManager())) {
            return;
        }
        dev.almuddaththir.mex.codex.CodexProgress progress =
            dev.almuddaththir.mex.codex.CodexProgress.get(player);
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
            new CodexSyncMessage(progress.getUnlocked(),
                dev.almuddaththir.mex.codex.CodexRegistry.size()));
    }

    /** Sends the owner a fresh management snapshot for an open Vaultling screen. */
    public static void sendVaultlingSync(net.minecraft.entity.player.ServerPlayerEntity player,
                                         dev.almuddaththir.mex.entity.VaultlingEntity vaultling) {
        if (player == null || player.connection == null || vaultling == null
            || !CHANNEL.isRemotePresent(player.connection.getNetworkManager())) {
            return;
        }
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
            new VaultlingSyncMessage(vaultling));
    }

    private MexNetwork() {
    }
}
