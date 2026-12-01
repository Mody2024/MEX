package dev.almuddaththir.mex.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.AbstractArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.fml.network.NetworkHooks;

/**
 * MEX ranged projectile: a magic bolt fired by MEX ranged creatures and bosses.
 * Deals damage on hit and applies a short slow, so ranged creatures are a real threat
 * without needing new arrow items.
 */
public class MexBoltEntity extends AbstractArrowEntity {
    public MexBoltEntity(EntityType<? extends MexBoltEntity> type, World world) {
        super(type, world);
        this.setDamage(3.0D);
    }

    public MexBoltEntity(EntityType<? extends MexBoltEntity> type, World world, LivingEntity shooter) {
        super(type, shooter, world);
        this.setDamage(3.0D);
    }

    @Override
    protected void onEntityHit(EntityRayTraceResult result) {
        super.onEntityHit(result);
        if (result.getEntity() instanceof LivingEntity && !this.world.isRemote) {
            LivingEntity target = (LivingEntity) result.getEntity();
            target.addPotionEffect(new EffectInstance(Effects.SLOWNESS, 40, 0));
        }
    }

    @Override
    protected ItemStack getArrowStack() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    public void writeAdditional(CompoundNBT compound) {
        super.writeAdditional(compound);
        compound.putDouble("MexBoltDamage", this.getDamage());
    }

    @Override
    public void readAdditional(CompoundNBT compound) {
        super.readAdditional(compound);
        if (compound.contains("MexBoltDamage")) {
            this.setDamage(compound.getDouble("MexBoltDamage"));
        }
    }

    @Override
    public IPacket<?> createSpawnPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

}
