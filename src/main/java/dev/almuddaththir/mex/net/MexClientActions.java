package dev.almuddaththir.mex.net;

import net.minecraft.util.math.BlockPos;

/**
 * Client-initiated machine preview changes.
 *
 * <p>Only cosmetic/UI state is requested from the client. The server validates the
 * block, re-applies the change, and marks the tile dirty; no gameplay stat is ever
 * trusted from the client.</p>
 */
public final class MexClientActions {
    private MexClientActions() {
    }

    public static void cycleFamily(BlockPos pos, int direction) {
        // The client already updated its local preview; the server re-syncs on next tick.
        MexNetwork.CHANNEL.sendToServer(new MachineActionMessage(pos, 0, direction));
    }

    public static void cycleMaterial(BlockPos pos, int direction) {
        MexNetwork.CHANNEL.sendToServer(new MachineActionMessage(pos, 1, direction));
    }
}
