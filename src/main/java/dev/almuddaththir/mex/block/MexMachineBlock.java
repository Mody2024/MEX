package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.machine.TileMachineBase;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.inventory.container.INamedContainerProvider;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.DirectionProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.fml.network.NetworkHooks;

/**
 * The shared block class for MEX machines. Machines face the player when placed,
 * open their GUI on right click, and drop their contents when broken.
 */
public class MexMachineBlock extends HorizontalBlock {
    public static final DirectionProperty FACING = HorizontalBlock.HORIZONTAL_FACING;
    /**
     * True while the machine is actually working (or, for the testing dummy, just after a
     * hit). Drives the animated active texture, the emitted light and the particle feedback,
     * so a machine's state is readable from across a room without opening its GUI.
     */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public MexMachineBlock() {
        super(Block.Properties.create(Material.IRON)
            .hardnessAndResistance(4.5F, 8.0F)
            .sound(SoundType.METAL)
            // Light emission is a block-state property in 1.16.5, so the lit variant glows.
            .setLightLevel(state -> state.get(LIT) ? 11 : 0)
            .setRequiresTool());
        this.setDefaultState(this.stateContainer.getBaseState()
            .with(FACING, Direction.NORTH)
            .with(LIT, Boolean.FALSE));
    }

    @Override
    protected void fillStateContainer(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** Server-side helper so tile entities can flag activity without touching block state API. */
    public static void setLit(World world, BlockPos pos, boolean lit) {
        if (world == null || world.isRemote) {
            return;
        }
        BlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof MexMachineBlock && state.get(LIT) != lit) {
            world.setBlockState(pos, state.with(LIT, lit), 2);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        return this.getDefaultState().with(FACING,
            context.getPlacementHorizontalFacing().getOpposite());
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (world.isRemote) {
            return ActionResultType.SUCCESS;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof INamedContainerProvider) {
            if (player instanceof ServerPlayerEntity) {
                NetworkHooks.openGui((ServerPlayerEntity) player,
                    (INamedContainerProvider) tile, pos);
            }
            return ActionResultType.CONSUME;
        }
        player.sendMessage(new TranslationTextComponent("message.mex.machine.broken"), player.getUniqueID());
        return ActionResultType.PASS;
    }

    @Override
    public void onReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean isMoving) {
        if (state.getBlock() != newState.getBlock()) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TileMachineBase) {
                ((TileMachineBase) tile).getItems().forEach(stack -> {
                    if (!stack.isEmpty()) {
                        InventoryHelper.spawnItemStack(world, pos.getX() + 0.5D,
                            pos.getY() + 1.0D, pos.getZ() + 0.5D, stack);
                    }
                });
                world.updateComparatorOutputLevel(pos, this);
            }
            super.onReplaced(state, world, pos, newState, isMoving);
        }
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return newTileEntity();
    }

    /** Subclasses supply their tile entity. */
    @Nullable
    protected TileEntity newTileEntity() {
        return null;
    }

    public static Direction facing(BlockState state) {
        return state.get(FACING);
    }
}
