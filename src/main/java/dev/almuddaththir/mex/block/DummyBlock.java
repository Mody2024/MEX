package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.machine.TileDummy;
import javax.annotation.Nullable;
import net.minecraft.tileentity.TileEntity;

/** Block for the MEX Combat Testing Dummy. */
public class DummyBlock extends MexMachineBlock {
    @Nullable
    @Override
    protected TileEntity newTileEntity() {
        return new TileDummy();
    }
}
