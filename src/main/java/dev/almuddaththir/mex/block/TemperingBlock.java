package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.machine.TileTempering;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockReader;

/** Block for the MEX tempering. */
public class TemperingBlock extends MexMachineBlock {
    @Nullable
    @Override
    protected TileEntity newTileEntity() {
        return new TileTempering();
    }
}
