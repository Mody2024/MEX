package dev.almuddaththir.mex.client;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

/**
 * Client-side lookup for machine tile entities.
 *
 * <p>Forge writes the clicked {@link BlockPos} into the extra data of every
 * {@code openGui} request, so a container factory can resolve the same tile entity the
 * server is using. That gives the GUI a live machine reference on the client, exactly
 * like a vanilla furnace: slots, the synced int array and the Assembly Station preview
 * all read real data instead of a stub.</p>
 *
 * <p>This class is only ever touched from container factories, which run exclusively
 * on the client, so a dedicated server never loads {@link Minecraft}.</p>
 */
public final class ClientMachines {
    private ClientMachines() {
    }

    @Nullable
    public static <T extends TileEntity> T tileAt(@Nullable BlockPos pos, Class<T> type) {
        if (pos == null) {
            return null;
        }
        ClientWorld world = Minecraft.getInstance().world;
        if (world == null) {
            return null;
        }
        if (!world.isBlockLoaded(pos)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(pos);
        return type.isInstance(tile) ? type.cast(tile) : null;
    }
}
