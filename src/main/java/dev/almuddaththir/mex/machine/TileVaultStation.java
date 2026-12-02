package dev.almuddaththir.mex.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import dev.almuddaththir.mex.entity.VaultlingEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/** Owner-claimed storage hub; only explicitly linked inventories receive items. */
public final class TileVaultStation extends TileEntity {
    private UUID owner;
    private final List<BlockPos> links=new ArrayList<>();
    public TileVaultStation(){super(dev.almuddaththir.mex.registry.MexTiles.VAULT_STATION.get());}
    public boolean isOwner(net.minecraft.entity.player.PlayerEntity p){return owner==null||owner.equals(p.getUniqueID());}
    public boolean claim(net.minecraft.entity.player.PlayerEntity p){if(!isOwner(p))return false;if(owner==null){owner=p.getUniqueID();markDirty();}return true;}
    public boolean link(BlockPos target,net.minecraft.entity.player.PlayerEntity p){
        if(!claim(p)||target.equals(pos)||!world.isBlockLoaded(target))return false;
        TileEntity te=world.getTileEntity(target);if(te==null||!te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,null).isPresent())return false;
        if(!links.contains(target)){if(links.size()>=16)return false;links.add(target);markDirty();}return true;
    }
    public boolean unlink(BlockPos target,net.minecraft.entity.player.PlayerEntity p){if(!isOwner(p))return false;boolean removed=links.remove(target);if(removed)markDirty();return removed;}
    public List<BlockPos> getLinks(){return new ArrayList<>(links);}
    public boolean deposit(VaultlingEntity vaultling){
        if(world==null||world.isRemote||owner==null||!owner.equals(vaultling.getOwnerId()))return false;
        boolean moved=false;
        for(BlockPos target:new ArrayList<>(links)){
            if(!world.isBlockLoaded(target))continue;TileEntity te=world.getTileEntity(target);if(te==null)continue;
            net.minecraftforge.common.util.LazyOptional<IItemHandler> optional=te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,null);
            if(!optional.isPresent())continue;IItemHandler handler=optional.orElse(null);if(handler==null)continue;
            for(int i=0;i<vaultling.getInventory().size();i++){
                net.minecraft.item.ItemStack stack=vaultling.getInventory().get(i);if(stack.isEmpty())continue;
                net.minecraft.item.ItemStack remainder=ItemHandlerHelper.insertItemStacked(handler,stack,false);
                if(remainder.getCount()!=stack.getCount()){vaultling.getInventory().set(i,remainder);moved=true;}
            }
        }
        if(moved)markDirty();return moved;
    }
    @Override public CompoundNBT write(CompoundNBT tag){
        super.write(tag);if(owner!=null)tag.putUniqueId("Owner",owner);ListNBT list=new ListNBT();
        for(BlockPos p:links){CompoundNBT n=new CompoundNBT();n.putLong("Pos",p.toLong());list.add(n);}tag.put("Links",list);return tag;
    }
    @Override public void read(net.minecraft.block.BlockState state, CompoundNBT tag) {
        super.read(state, tag);owner=tag.hasUniqueId("Owner")?tag.getUniqueId("Owner"):null;links.clear();
        ListNBT list=tag.getList("Links",Constants.NBT.TAG_COMPOUND);for(int i=0;i<list.size()&&i<16;i++)links.add(BlockPos.fromLong(list.getCompound(i).getLong("Pos")));
    }
}
