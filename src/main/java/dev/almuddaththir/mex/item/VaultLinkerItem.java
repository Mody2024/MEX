package dev.almuddaththir.mex.item;

import java.util.List;
import javax.annotation.Nullable;
import dev.almuddaththir.mex.machine.TileVaultStation;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/** Select a station with right-click, then link containers; sneak-right-click unlinks. */
public final class VaultLinkerItem extends Item {
    private static final String KEY="VaultStation";
    public VaultLinkerItem(Properties properties){super(properties);}
    @Override public ActionResultType onItemUse(ItemUseContext c){
        World w=c.getWorld();PlayerEntity p=c.getPlayer();if(p==null)return ActionResultType.PASS;if(w.isRemote)return ActionResultType.SUCCESS;
        BlockPos target=c.getPos();ItemStack held=c.getItem();net.minecraft.tileentity.TileEntity te=w.getTileEntity(target);
        if(te instanceof TileVaultStation){TileVaultStation station=(TileVaultStation)te;
            if(!station.claim(p)){p.sendMessage(new TranslationTextComponent("message.mex.vault_station.not_owner"),p.getUniqueID());return ActionResultType.FAIL;}
            CompoundNBT selected=new CompoundNBT();selected.putInt("X",target.getX());selected.putInt("Y",target.getY());selected.putInt("Z",target.getZ());held.getOrCreateTag().put(KEY,selected);
            p.sendMessage(new TranslationTextComponent("message.mex.vault_station.selected"),p.getUniqueID());return ActionResultType.SUCCESS;}
        CompoundNBT root=held.getTag();if(root==null||!root.contains(KEY)){p.sendMessage(new TranslationTextComponent("message.mex.vault_linker.select_first"),p.getUniqueID());return ActionResultType.FAIL;}
        CompoundNBT n=root.getCompound(KEY);BlockPos stationPos=new BlockPos(n.getInt("X"),n.getInt("Y"),n.getInt("Z"));
        if(!w.isBlockLoaded(stationPos)||!(w.getTileEntity(stationPos) instanceof TileVaultStation)){p.sendMessage(new TranslationTextComponent("message.mex.vault_linker.station_missing"),p.getUniqueID());return ActionResultType.FAIL;}
        TileVaultStation station=(TileVaultStation)w.getTileEntity(stationPos);boolean ok=p.isSneaking()?station.unlink(target,p):station.link(target,p);
        p.sendMessage(new TranslationTextComponent(ok?(p.isSneaking()?"message.mex.vault_linker.unlinked":"message.mex.vault_linker.linked"):"message.mex.vault_linker.invalid"),p.getUniqueID());
        return ok?ActionResultType.SUCCESS:ActionResultType.FAIL;
    }
    @Override public void addInformation(ItemStack stack,@Nullable World world,List<ITextComponent> tooltip,ITooltipFlag flag){
        tooltip.add(new TranslationTextComponent("tooltip.mex.vault_linker").mergeStyle(TextFormatting.GRAY));CompoundNBT n=stack.getTag();
        if(n!=null&&n.contains(KEY)){CompoundNBT p=n.getCompound(KEY);tooltip.add(new TranslationTextComponent("tooltip.mex.vault_linker_selected",p.getInt("X"),p.getInt("Y"),p.getInt("Z")).mergeStyle(TextFormatting.AQUA));}
    }
}
