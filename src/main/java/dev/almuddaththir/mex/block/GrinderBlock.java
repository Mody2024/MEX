package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.machine.TileGrinder;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockReader;

/** Block for the MEX grinder. */
public class GrinderBlock extends MexMachineBlock {
    @Nullable
    @Override
    protected TileEntity newTileEntity() {
        return new TileGrinder();
    }
}
