package dev.almuddaththir.mex.entity;

import dev.almuddaththir.mex.container.VaultlingContainer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.INamedContainerProvider;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.fml.network.NetworkHooks;

/** Opens the Vaultling inventory through Forge's container network helper. */
public final class VaultlingOpenProvider implements INamedContainerProvider {
    private final VaultlingEntity vaultling;

    public VaultlingOpenProvider(VaultlingEntity vaultling) {
        this.vaultling = vaultling;
    }

    @Override
    public ITextComponent getDisplayName() {
        return new TranslationTextComponent("container.mex.vaultling");
    }

    @Override
    public Container createMenu(int windowId, PlayerInventory playerInventory, PlayerEntity player) {
        return new VaultlingContainer(windowId, playerInventory, vaultling);
    }

    public static void open(ServerPlayerEntity player, VaultlingEntity vaultling) {
        dev.almuddaththir.mex.net.MexNetwork.sendVaultlingSync(player, vaultling);
        NetworkHooks.openGui(player, new VaultlingOpenProvider(vaultling),
            (PacketBuffer buffer) -> {
                buffer.writeVarInt(vaultling.getSlotCount());
                buffer.writeVarInt(vaultling.getEntityId());
            });
    }
}
