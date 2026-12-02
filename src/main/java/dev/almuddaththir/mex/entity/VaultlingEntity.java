package dev.almuddaththir.mex.entity;

import dev.almuddaththir.mex.registry.MexItems;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.controller.FlyingMovementController;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.LookRandomlyGoal;
import net.minecraft.entity.AgeableEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.FlyingPathNavigator;
import net.minecraft.pathfinding.PathNavigator;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.items.ItemHandlerHelper;

/** Floating mechanical storage companion with owner-only inventory and station routing. */
public class VaultlingEntity extends TameableEntity {
    private static final int BASE_SLOTS = 9, MAX_SLOTS = 36, BASE_CAPACITY = 9;
    private static final DataParameter<Integer> POD_LEVEL = EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> STORED_COUNT = EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    private static final DataParameter<BlockPos> HOME = EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.BLOCK_POS);
    private static final DataParameter<Integer> STATE = EntityDataManager.createKey(VaultlingEntity.class, DataSerializers.VARINT);
    public static final int STATE_FOLLOW=0, STATE_GOING_HOME=1, STATE_UNLOADING=2, STATE_RETURNING=3, STATE_STAYING=4;
    private NonNullList<ItemStack> inventory = NonNullList.withSize(BASE_SLOTS, ItemStack.EMPTY);
    private NonNullList<String> filters = NonNullList.withSize(BASE_SLOTS, "");
    private NonNullList<String> protectedItems = NonNullList.create();
    private int unloadCooldown;

    public VaultlingEntity(EntityType<? extends VaultlingEntity> type, World world) {
        super(type, world); this.moveController = new FlyingMovementController(this, 12, true);
        this.setNoGravity(true); this.experienceValue = 0;
    }
    public static AttributeModifierMap.MutableAttribute registerAttributes() {
        return MobEntity.func_233666_p_().createMutableAttribute(Attributes.MAX_HEALTH,30.0D)
            .createMutableAttribute(Attributes.MOVEMENT_SPEED,0.32D).createMutableAttribute(Attributes.FLYING_SPEED,0.55D)
            .createMutableAttribute(Attributes.FOLLOW_RANGE,48.0D);
    }
    @Override protected void registerGoals() {
        this.goalSelector.addGoal(1,new LookAtGoal(this,PlayerEntity.class,8.0F));
        this.goalSelector.addGoal(2,new LookRandomlyGoal(this));
    }
    @Override protected PathNavigator createNavigator(World world) {
        FlyingPathNavigator n=new FlyingPathNavigator(this,world); n.setCanOpenDoors(false); n.setCanSwim(true); n.setCanEnterDoors(true); return n;
    }
    @Override protected void registerData() {
        super.registerData(); this.dataManager.register(POD_LEVEL,0); this.dataManager.register(STORED_COUNT,0);
        this.dataManager.register(HOME,BlockPos.ZERO); this.dataManager.register(STATE,STATE_FOLLOW);
    }
    public int getPodLevel(){return dataManager.get(POD_LEVEL);}
    public int getSlotCount(){return Math.min(MAX_SLOTS,BASE_SLOTS+getPodLevel()*9);}
    public int getCapacityPerSlot(){return BASE_CAPACITY+getPodLevel()*9;}
    public NonNullList<ItemStack> getInventory(){
        if(inventory.size()!=getSlotCount()){NonNullList<ItemStack> n=NonNullList.withSize(getSlotCount(),ItemStack.EMPTY);
            for(int i=0;i<Math.min(inventory.size(),n.size());i++)n.set(i,inventory.get(i)); inventory=n;} return inventory;
    }
    public void upgradePod(){if(getPodLevel()<3){dataManager.set(POD_LEVEL,getPodLevel()+1);getInventory();}}
    public void setFilter(int slot,String filter){if(slot>=0&&slot<filters.size())filters.set(slot,filter==null?"":filter);}
    public String getFilter(int slot){return slot>=0&&slot<filters.size()?filters.get(slot):"";}
    public void addProtectedItem(String id){if(!protectedItems.contains(id))protectedItems.add(id);}
    public boolean isProtected(ItemStack stack){String id=stack.getItem().getRegistryName()==null?"":stack.getItem().getRegistryName().toString();return protectedItems.contains(id);}
    public int getStoredCount(){int n=0;for(ItemStack s:getInventory())n+=s.getCount();return n;}
    public ItemStack insert(ItemStack stack){
        if(stack.isEmpty())return ItemStack.EMPTY; String id=stack.getItem().getRegistryName()==null?"":stack.getItem().getRegistryName().toString();
        ItemStack left=stack.copy(); NonNullList<ItemStack> inv=getInventory();
        for(int i=0;i<inv.size()&&!left.isEmpty();i++){String f=getFilter(i);if(!f.isEmpty()&&!f.equals(id))continue;
            ItemStack old=inv.get(i); if(!old.isEmpty()&&ItemStack.areItemsEqual(old,left)&&ItemStack.areItemStackTagsEqual(old,left)){
                int move=Math.min(getCapacityPerSlot()-old.getCount(),left.getCount());if(move>0){old.grow(move);left.shrink(move);}}
        }
        for(int i=0;i<inv.size()&&!left.isEmpty();i++){if(!inv.get(i).isEmpty())continue;String f=getFilter(i);if(!f.isEmpty()&&!f.equals(id))continue;
            int move=Math.min(getCapacityPerSlot(),left.getCount());ItemStack placed=left.copy();placed.setCount(move);inv.set(i,placed);left.shrink(move);}
        dataManager.set(STORED_COUNT,getStoredCount());return left;
    }
    public boolean isOwner(LivingEntity e){UUID id=getOwnerId();return isTamed()&&id!=null&&id.equals(e.getUniqueID());}
    public void commandFollow(){dataManager.set(STATE,STATE_FOLLOW);getNavigator().clearPath();}
    public void commandStay(){setHome(getPosition());dataManager.set(STATE,STATE_STAYING);getNavigator().clearPath();}
    public boolean commandReturnHome(){if(getHome().equals(BlockPos.ZERO))return false;dataManager.set(STATE,STATE_GOING_HOME);getNavigator().clearPath();return true;}
    public void setHome(BlockPos p){dataManager.set(HOME,p);}
    public BlockPos getHome(){return dataManager.get(HOME);}
    // MCP 1.16.5 (20210309) names MobEntity's interaction hook getEntityInteractionResult.
    @Override public ActionResultType getEntityInteractionResult(PlayerEntity player, Hand hand) {
        ItemStack held=player.getHeldItem(hand);
        if(!isTamed()&&held.getItem()==MexItems.VAULT_CORE.get()){
            if(!world.isRemote){setTamedBy(player);setOwnerId(player.getUniqueID());getNavigator().clearPath();if(!player.abilities.isCreativeMode)held.shrink(1);playSound(SoundEvents.BLOCK_BEACON_ACTIVATE,1.0F,1.6F);}return ActionResultType.SUCCESS;
        }
        if(!isOwner(player)){if(!world.isRemote)player.sendMessage(new TranslationTextComponent("message.mex.vaultling.not_owner"),player.getUniqueID());return ActionResultType.FAIL;}
        if(!held.isEmpty()&&held.getItem()==MexItems.VAULT_CORE.get()&&getPodLevel()<3){
            if(!world.isRemote){upgradePod();if(!player.abilities.isCreativeMode)held.shrink(1);playSound(SoundEvents.BLOCK_ANVIL_USE,0.8F,1.4F);}return ActionResultType.SUCCESS;
        }
        if(!world.isRemote&&player instanceof ServerPlayerEntity)VaultlingOpenProvider.open((ServerPlayerEntity)player,this);
        return ActionResultType.SUCCESS;
    }
    @Override public VaultlingEntity createChild(net.minecraft.world.server.ServerWorld world,AgeableEntity mate){
        VaultlingEntity child=dev.almuddaththir.mex.registry.MexEntities.VAULTLING.get().create(world);
        if(child!=null&&isTamed()&&getOwnerId()!=null)child.setOwnerId(getOwnerId());return child;
    }
    @Override protected float getStandingEyeHeight(net.minecraft.entity.Pose pose,net.minecraft.entity.EntitySize size){return getSize(pose).height*0.62F;}
    @Override public boolean isInvulnerableTo(DamageSource source){return source==DamageSource.IN_WALL||super.isInvulnerableTo(source);}
    @Override public boolean canDespawn(double distance){return false;}
    @Override public void livingTick(){
        super.livingTick();if(world.isRemote)return;int state=dataManager.get(STATE);
        if(ticksExisted%10==0)dataManager.set(STORED_COUNT,getStoredCount());
        if(state!=STATE_STAYING&&(getNavigator().noPath()||ticksExisted%40==0)){
            LivingEntity owner=getOwner();
            if(state==STATE_FOLLOW&&owner!=null&&getDistanceSq(owner)>48.0D)getNavigator().tryMoveToEntityLiving(owner,1.3D);
            else if((state==STATE_GOING_HOME||state==STATE_RETURNING)&&!getHome().equals(BlockPos.ZERO)){
                if(getDistanceSq(getHome().getX()+0.5D,getHome().getY()+1.0D,getHome().getZ()+0.5D)<6.0D){
                    if(state==STATE_GOING_HOME){dataManager.set(STATE,STATE_UNLOADING);unloadCooldown=20;}
                    else dataManager.set(STATE,STATE_FOLLOW);
                }else getNavigator().tryMoveToXYZ(getHome().getX()+0.5D,getHome().getY()+1.0D,getHome().getZ()+0.5D,1.2D);
            }
        }
        if(state==STATE_UNLOADING&&--unloadCooldown<=0){
            unloadCooldown=20;
            net.minecraft.tileentity.TileEntity tile=world.getTileEntity(getHome());
            if(tile instanceof dev.almuddaththir.mex.machine.TileVaultStation){
                if(!((dev.almuddaththir.mex.machine.TileVaultStation)tile).deposit(this)){
                    dataManager.set(STATE,STATE_STAYING);getNavigator().clearPath();
                }else if(getStoredCount()==0){dataManager.set(STATE,STATE_STAYING);getNavigator().clearPath();}
            }else{dataManager.set(STATE,STATE_STAYING);getNavigator().clearPath();}
        }
    }
    @Override public void writeAdditional(CompoundNBT c){
        super.writeAdditional(c);ItemStackHelper.saveAllItems(c,getInventory(),true);c.putInt("PodLevel",getPodLevel());c.putInt("VaultSlots",getInventory().size());
        c.putInt("VaultState",dataManager.get(STATE));c.putInt("HomeX",getHome().getX());c.putInt("HomeY",getHome().getY());c.putInt("HomeZ",getHome().getZ());
        CompoundNBT f=new CompoundNBT();for(int i=0;i<filters.size();i++)if(!filters.get(i).isEmpty())f.putString("S"+i,filters.get(i));c.put("Filters",f);
        CompoundNBT p=new CompoundNBT();for(int i=0;i<protectedItems.size();i++)p.putString("I"+i,protectedItems.get(i));c.put("Protected",p);
    }
    @Override public void readAdditional(CompoundNBT c){
        super.readAdditional(c);dataManager.set(POD_LEVEL,MathHelper.clamp(c.getInt("PodLevel"),0,3));
        NonNullList<ItemStack> n=NonNullList.withSize(Math.max(BASE_SLOTS,Math.min(MAX_SLOTS,c.getInt("VaultSlots"))),ItemStack.EMPTY);
        ItemStackHelper.loadAllItems(c,n);inventory=NonNullList.withSize(getSlotCount(),ItemStack.EMPTY);
        for(int i=0;i<Math.min(n.size(),inventory.size());i++)inventory.set(i,n.get(i));
        dataManager.set(STATE,MathHelper.clamp(c.getInt("VaultState"),STATE_FOLLOW,STATE_STAYING));
        dataManager.set(HOME,new BlockPos(c.getInt("HomeX"),c.getInt("HomeY"),c.getInt("HomeZ")));
        filters=NonNullList.withSize(getSlotCount(),"");CompoundNBT f=c.getCompound("Filters");
        for(String k:f.keySet())if(k.startsWith("S")){int i=Integer.parseInt(k.substring(1));if(i>=0&&i<filters.size())filters.set(i,f.getString(k));}
        protectedItems=NonNullList.create();CompoundNBT p=c.getCompound("Protected");for(String k:p.keySet())protectedItems.add(p.getString(k));
    }
    @Override protected void dropInventory(){super.dropInventory();for(ItemStack s:getInventory())if(!s.isEmpty())entityDropItem(s);}
    @Override protected void updateFallState(double y,boolean onGround,BlockState state,BlockPos pos){}
    @Override public void onDeath(DamageSource cause){super.onDeath(cause);if(!world.isRemote)for(ItemStack s:getInventory())if(!s.isEmpty())world.addEntity(new ItemEntity(world,getPosX(),getPosY(),getPosZ(),s));}
    @Override public boolean isOnLadder(){return false;}
    @Override public boolean isAggressive(){return false;}
    @Override protected int calculateFallDamage(float distance,float multiplier){return 0;}
    @Override public boolean canBreatheUnderwater(){return true;}
    public static boolean canOpen(PlayerEntity p,VaultlingEntity v){return v.isTamed()&&v.isOwner(p);}
    public void absorbNearbyDrops(PlayerEntity owner,double radius){
        if(world.isRemote)return;for(ItemEntity item:world.getEntitiesWithinAABB(ItemEntity.class,getBoundingBox().grow(radius))){
            if(item.isAlive()&&item.getItem().getItem().getRegistryName()!=null){ItemStack before=item.getItem();ItemStack rem=insert(before);
                if(rem.getCount()!=before.getCount()){if(rem.isEmpty())item.remove();else item.setItem(rem);}}
        }
    }
}
