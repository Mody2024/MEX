package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.machine.TileDummy;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * Block for the MEX Combat Testing Dummy.
 *
 * <p>Striking it is handled by the weapon code (left click or a charged thrust resolve
 * against the dummy's tile instead of an entity). Right click repeats the readout, sneak +
 * right click resets the meter, and the block is mined normally while sneaking.</p>
 */
public class DummyBlock extends MexMachineBlock {
    @Nullable
    @Override
    protected TileEntity newTileEntity() {
        return new TileDummy();
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (world.isRemote) {
            return ActionResultType.SUCCESS;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileDummy)) {
            return ActionResultType.PASS;
        }
        TileDummy dummy = (TileDummy) tile;
        if (player.isSneaking()) {
            dummy.reset();
            player.sendStatusMessage(new TranslationTextComponent("message.mex.dummy.reset"), true);
        } else {
            player.sendStatusMessage(dummy.describe(), true);
        }
        return ActionResultType.CONSUME;
    }
}
