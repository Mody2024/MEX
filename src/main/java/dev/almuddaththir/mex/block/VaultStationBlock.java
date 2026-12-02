package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import dev.almuddaththir.mex.machine.TileVaultStation;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;

/** Manual home and storage station for a Vaultling. */
public final class VaultStationBlock extends Block {
    public VaultStationBlock(){super(Block.Properties.create(Material.IRON).hardnessAndResistance(4.0F,6.0F).sound(SoundType.METAL).setRequiresTool());}
    @Override public boolean hasTileEntity(BlockState state){return true;}
    @Nullable @Override public TileEntity createTileEntity(BlockState state,IBlockReader world){return new TileVaultStation();}
    @Override public ActionResultType onBlockActivated(BlockState state,World world,BlockPos pos,PlayerEntity player,Hand hand,BlockRayTraceResult hit){
        if(world.isRemote)return ActionResultType.SUCCESS;TileEntity raw=world.getTileEntity(pos);if(!(raw instanceof TileVaultStation))return ActionResultType.PASS;
        TileVaultStation station=(TileVaultStation)raw;if(!station.claim(player)){player.sendMessage(new TranslationTextComponent("message.mex.vault_station.not_owner"),player.getUniqueID());return ActionResultType.FAIL;}
        int assigned=0;for(VaultlingEntity v:world.getEntitiesWithinAABB(VaultlingEntity.class,new net.minecraft.util.math.AxisAlignedBB(pos).grow(8.0D))){
            if(v.isOwner(player)){v.setHome(pos);assigned++;}}
        player.sendMessage(new TranslationTextComponent("message.mex.vault_station.ready",station.getLinks().size(),assigned),player.getUniqueID());return ActionResultType.CONSUME;
    }
}
