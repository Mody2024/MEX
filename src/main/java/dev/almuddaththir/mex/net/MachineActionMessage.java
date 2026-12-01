package dev.almuddaththir.mex.net;

import dev.almuddaththir.mex.machine.TileAssembler;
import java.util.function.Supplier;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.network.NetworkEvent;

/** Client -> server request to change the Assembly Station preview. */
public final class MachineActionMessage {
    private final BlockPos pos;
    private final int action;
    private final int direction;

    public MachineActionMessage(BlockPos pos, int action, int direction) {
        this.pos = pos;
        this.action = action;
        this.direction = direction;
    }

    public static void encode(MachineActionMessage message, PacketBuffer buffer) {
        buffer.writeBlockPos(message.pos);
        buffer.writeByte(message.action);
        buffer.writeByte(message.direction);
    }

    public static MachineActionMessage decode(PacketBuffer buffer) {
        return new MachineActionMessage(buffer.readBlockPos(), buffer.readByte(), buffer.readByte());
    }

    public static void handle(MachineActionMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayerEntity player = ctx.getSender();
            if (player == null) {
                return;
            }
            if (player.getDistanceSq(message.pos.getX() + 0.5D, message.pos.getY() + 0.5D,
                message.pos.getZ() + 0.5D) > 64.0D) {
                return;
            }
            TileEntity tile = player.world.getTileEntity(message.pos);
            if (!(tile instanceof TileAssembler)) {
                return;
            }
            TileAssembler assembler = (TileAssembler) tile;
            int direction = message.direction >= 0 ? 1 : -1;
            if (message.action == 0) {
                assembler.cycleFamily(direction);
            } else {
                assembler.cycleMaterial(direction);
            }
            assembler.markDirty();
            player.world.notifyBlockUpdate(message.pos,
                player.world.getBlockState(message.pos),
                player.world.getBlockState(message.pos), 3);
        });
        ctx.setPacketHandled(true);
    }
}
