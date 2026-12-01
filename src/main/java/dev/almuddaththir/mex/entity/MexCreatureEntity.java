package dev.almuddaththir.mex.entity;

import dev.almuddaththir.mex.entity.ai.BurrowGoal;
import dev.almuddaththir.mex.entity.ai.LeapAttackGoal;
import dev.almuddaththir.mex.entity.ai.RangedAttackGoal;
import dev.almuddaththir.mex.entity.ai.SummonGoal;
import java.util.List;
import java.util.Random;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.LookRandomlyGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.NearestAttackableTargetGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WaterAvoidingRandomWalkingGoal;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The runtime entity for every MEX creature.
 *
 * <p>One class, many archetypes: stats come from {@link MobArchetype} and the AI package
 * is assembled from the behaviour kind, so each creature behaves differently without
 * duplicating thirty nearly identical classes.</p>
 */
public class MexCreatureEntity extends MonsterEntity {
    private final String archetypeId;
    private int staggerTicks;
    private int summonCooldown;

    public MexCreatureEntity(EntityType<? extends MexCreatureEntity> type, World world, String archetypeId) {
        super(type, world);
        this.archetypeId = archetypeId;
        MobArchetype archetype = getArchetype();
        if (archetype != null) {
            this.experienceValue = archetype.experience;
            applyArchetypeStats(archetype);
            // MobEntity may invoke the overridden registerGoals() from its constructor,
            // before archetypeId is assigned. Rebuild the selectors now that this
            // entity's archetype is available; the early invocation intentionally adds none.
            registerGoals();
        }
    }

    public MobArchetype getArchetype() {
        return MobArchetypes.get(archetypeId);
    }

    public String getArchetypeId() {
        return archetypeId;
    }

    private void applyArchetypeStats(MobArchetype archetype) {
        setAttributeValue(Attributes.MAX_HEALTH, archetype.health);
        setHealth((float) archetype.health);
        setAttributeValue(Attributes.ATTACK_DAMAGE, archetype.damage);
        setAttributeValue(Attributes.MOVEMENT_SPEED, archetype.speed);
        setAttributeValue(Attributes.FOLLOW_RANGE, archetype.followRange);
        setAttributeValue(Attributes.ARMOR, archetype.behaviour == MobArchetype.Behaviour.TANK ? 8.0D : 2.0D);
        setAttributeValue(Attributes.KNOCKBACK_RESISTANCE,
            archetype.behaviour == MobArchetype.Behaviour.TANK ? 0.6D : 0.0D);
        if (archetype.behaviour == MobArchetype.Behaviour.FLYER) {
            setNoGravity(true);
        }
    }

    private void setAttributeValue(net.minecraft.entity.ai.attributes.Attribute attribute, double value) {
        net.minecraft.entity.ai.attributes.ModifiableAttributeInstance instance = getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public static AttributeModifierMap.MutableAttribute baseAttributes() {
        return MobEntity.func_233666_p_()
            .createMutableAttribute(Attributes.MAX_HEALTH, 20.0D)
            .createMutableAttribute(Attributes.ATTACK_DAMAGE, 4.0D)
            .createMutableAttribute(Attributes.MOVEMENT_SPEED, 0.25D)
            .createMutableAttribute(Attributes.FOLLOW_RANGE, 28.0D)
            .createMutableAttribute(Attributes.ARMOR, 2.0D);
    }

    @Override
    protected void registerGoals() {
        MobArchetype archetype = getArchetype();
        if (archetype == null) {
            return;
        }
        this.goalSelector.addGoal(0, new SwimGoal(this));
        switch (archetype.behaviour) {
            case RANGED:
                this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0D, 30, 14.0F));
                this.goalSelector.addGoal(2, new WaterAvoidingRandomWalkingGoal(this, 1.0D));
                break;
            case LEAPER:
                this.goalSelector.addGoal(1, new LeapAttackGoal(this, 1.0D, 18));
                this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25D, false));
                this.goalSelector.addGoal(3, new WaterAvoidingRandomWalkingGoal(this, 1.0D));
                break;
            case BURROWER:
                this.goalSelector.addGoal(1, new BurrowGoal(this));
                this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, false));
                this.goalSelector.addGoal(3, new WaterAvoidingRandomWalkingGoal(this, 1.0D));
                break;
            case SUMMONER:
                this.goalSelector.addGoal(1, new SummonGoal(this, 160));
                this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true));
                this.goalSelector.addGoal(3, new WaterAvoidingRandomWalkingGoal(this, 0.9D));
                break;
            case BERSERKER:
            case TANK:
            default:
                this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
                this.goalSelector.addGoal(2, new WaterAvoidingRandomWalkingGoal(this, 0.9D));
                break;
        }
        this.goalSelector.addGoal(6, new LookAtGoal(this, PlayerEntity.class, 8.0F));
        this.goalSelector.addGoal(7, new LookRandomlyGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, PlayerEntity.class, true));
    }

    @Override
    public void livingTick() {
        super.livingTick();
        if (staggerTicks > 0) {
            staggerTicks--;
        }
        if (summonCooldown > 0) {
            summonCooldown--;
        }
        if (!this.world.isRemote && getArchetype() != null
            && getArchetype().behaviour == MobArchetype.Behaviour.BERSERKER
            && this.getHealth() < this.getMaxHealth() * 0.35F && this.ticksExisted % 100 == 0) {
            // Berserkers ignite nearby ground and themselves briefly.
            this.setFire(2);
        }
    }

    /** Called by MEX weapons when a stagger proc lands. */
    public void applyStagger(int ticks) {
        this.staggerTicks = Math.max(this.staggerTicks, ticks);
    }

    public boolean isStaggered() {
        return staggerTicks > 0;
    }

    public int getSummonCooldown() {
        return summonCooldown;
    }

    public void setSummonCooldown(int ticks) {
        this.summonCooldown = ticks;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        boolean result = super.attackEntityFrom(source, amount);
        if (result && !this.world.isRemote && getArchetype() != null
            && getArchetype().behaviour == MobArchetype.Behaviour.BERSERKER
            && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.setFire(4);
        }
        return result;
    }

    @Override
    protected void dropSpecialItems(DamageSource source, int looting, boolean recentlyHit) {
        super.dropSpecialItems(source, looting, recentlyHit);
        MobArchetype archetype = getArchetype();
        if (archetype == null || archetype.dropItemId == null || archetype.dropItemId.isEmpty()) {
            return;
        }
        ResourceLocation location = new ResourceLocation(archetype.dropItemId);
        Item item = ForgeRegistries.ITEMS.getValue(location);
        if (item == null) {
            return;
        }
        int count = archetype.dropMin + this.world.rand.nextInt(
            Math.max(1, archetype.dropMax - archetype.dropMin + 1)) + looting;
        if (count > 0) {
            this.entityDropItem(new ItemStack(item, count));
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        MobArchetype archetype = getArchetype();
        if (archetype != null && "blob".equals(archetype.bodyShape)) {
            return SoundEvents.ENTITY_SLIME_HURT;
        }
        return SoundEvents.ENTITY_ZOMBIE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        MobArchetype archetype = getArchetype();
        if (archetype != null && "blob".equals(archetype.bodyShape)) {
            return SoundEvents.ENTITY_SLIME_DEATH;
        }
        return SoundEvents.ENTITY_ZOMBIE_DEATH;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_ZOMBIE_AMBIENT;
    }

    @Override
    public void writeAdditional(CompoundNBT compound) {
        super.writeAdditional(compound);
        compound.putString("MexArchetype", archetypeId);
        compound.putInt("MexStagger", staggerTicks);
    }

    @Override
    public void readAdditional(CompoundNBT compound) {
        super.readAdditional(compound);
        staggerTicks = compound.getInt("MexStagger");
    }

    /** Helper used by summoner AI to pick a sensible minion for this creature. */
    public String pickSummonArchetype(Random random) {
        switch (archetypeId) {
            case "hollow_king": return "hollow_soldier";
            case "broodmother": return "cave_leaper";
            case "rootbound": return "thorn_beast";
            case "outlaw_captain": return "bandit";
            case "corrupted_treant": return "thorn_beast";
            case "rift_monarch": return "voidling";
            default: return "hollow_soldier";
        }
    }

    /** Distance-aware aggro so creatures do not all path toward the player at once. */
    public boolean shouldAggro(LivingEntity target) {
        MobArchetype archetype = getArchetype();
        if (archetype == null) {
            return true;
        }
        return this.getDistanceSq(target) < archetype.followRange * archetype.followRange;
    }

    public List<String> getStatusLines() {
        return java.util.Collections.singletonList(archetypeId);
    }

    @Override
    public boolean canSpawn(net.minecraft.world.IWorld worldIn, SpawnReason reason) {
        MobArchetype archetype = getArchetype();
        BlockPos pos = new BlockPos(this.getPosX(), this.getPosYEye(), this.getPosZ());
        if (archetype != null && archetype.behaviour == MobArchetype.Behaviour.BURROWER) {
            return pos.getY() < 55;
        }
        return super.canSpawn(worldIn, reason);
    }
}
