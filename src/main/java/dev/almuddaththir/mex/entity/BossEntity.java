package dev.almuddaththir.mex.entity;

import dev.almuddaththir.mex.registry.MexCreatures;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.BossInfo;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerBossInfo;

/**
 * Boss behaviour layered on top of the shared creature implementation.
 *
 * <p>Adds: a server boss bar, phase transitions at archetype-defined health thresholds,
 * per-phase mechanics, and a damage cap so single hits cannot skip phases.</p>
 */
public class BossEntity extends MexCreatureEntity {
    private final ServerBossInfo bossInfo =
        new ServerBossInfo(new StringTextComponent("MEX Boss"), BossInfo.Color.RED, BossInfo.Overlay.PROGRESS);
    private int phaseIndex;
    private int mechanicCooldown;

    public BossEntity(EntityType<? extends MexCreatureEntity> type, World world, String archetypeId) {
        super(type, world, archetypeId);
        this.setCustomName(getBossName());
        this.setCustomNameVisible(true);
        this.bossInfo.setVisible(true);
        this.experienceValue = getArchetype() == null ? 200 : getArchetype().experience;
    }

    private net.minecraft.util.text.ITextComponent getBossName() {
        MobArchetype archetype = getArchetype();
        return new TranslationTextComponent(archetype == null ? "boss.mex.unknown"
            : archetype.getDisplayKey()).mergeStyle(TextFormatting.DARK_RED);
    }

    @Override
    public void livingTick() {
        super.livingTick();
        if (this.world.isRemote) {
            return;
        }
        this.bossInfo.setPercent(this.getHealth() / this.getMaxHealth());
        if (mechanicCooldown > 0) {
            mechanicCooldown--;
        }
        updatePhase();
    }

    private void updatePhase() {
        MobArchetype archetype = getArchetype();
        if (archetype == null) {
            return;
        }
        BossArchetypes.BossPhase[] phases = BossArchetypes.phases(archetype.id);
        float ratio = this.getHealth() / this.getMaxHealth();
        int target = 0;
        for (int i = 0; i < phases.length; i++) {
            if (ratio <= phases[i].threshold) {
                target = i;
            }
        }
        if (target > phaseIndex) {
            phaseIndex = target;
            this.bossInfo.setColor(phaseIndex >= 2 ? BossInfo.Color.PURPLE : BossInfo.Color.RED);
            this.playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.6F, 0.7F);
            if (this.getAttackTarget() instanceof PlayerEntity) {
                this.getAttackTarget().sendMessage(new TranslationTextComponent(
                    "boss.mex.phase_change", phases[phaseIndex].mechanic), this.getUniqueID());
            }
            mechanicCooldown = 20;
        }
        if (mechanicCooldown == 0 && this.ticksExisted % 60 == 0) {
            runMechanic(archetype.id, phaseIndex);
            mechanicCooldown = 40;
        }
    }

    private void runMechanic(String id, int phase) {
        LivingEntity target = this.getAttackTarget();
        if (target == null) {
            return;
        }
        telegraph(id, target);
        switch (id) {
            case "ironbound_warden":
                if (phase >= 1) {
                    shockwave(4.0F, 5.0D);
                }
                break;
            case "hollow_king":
                if (phase >= 1) {
                    summonMinions(2);
                }
                break;
            case "broodmother":
                summonMinions(3);
                break;
            case "astral_engine":
                if (target.getDistanceSq(this) < 400.0D) {
                    target.attackEntityFrom(DamageSource.causeMobDamage(this), 6.0F);
                }
                break;
            case "rootbound":
                if (phase >= 2) {
                    this.heal(4.0F);
                }
                break;
            case "ashen_tyrant":
                if (target.getDistanceSq(this) < 36.0D) {
                    target.setFire(5);
                }
                break;
            case "crystal_devourer":
                if (phase >= 1) {
                    shockwave(3.0F, 4.0D);
                }
                break;
            case "drowned_sovereign":
                target.addPotionEffect(new net.minecraft.potion.EffectInstance(
                    net.minecraft.potion.Effects.SLOWNESS, 60, 1));
                break;
            case "rift_monarch":
                summonMinions(3);
                teleportNear(target);
                break;
            case "rift_guardian":
                if (phase >= 1) {
                    shockwave(5.0F, 6.0D);
                }
                break;
            case "the_first_smith":
                if (phase >= 2) {
                    this.heal(6.0F);
                    summonMinions(1);
                }
                break;
            default:
                break;
        }
    }

    /**
     * Each boss telegraphs its mechanic with its own particle signature, so a fight is
     * readable before the damage lands. Density is configurable; 0 disables all of it.
     */
    private void telegraph(String id, LivingEntity target) {
        double x = this.getPosX();
        double y = this.getPosY() + this.getHeight() * 0.55D;
        double z = this.getPosZ();
        double tx = target.getPosX();
        double ty = target.getPosY() + target.getHeight() * 0.6D;
        double tz = target.getPosZ();
        switch (id) {
            case "hollow_king":
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.SOUL, 26, 1.4D, 0.03D);
                break;
            case "broodmother":
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.POOF, 18, 1.2D, 0.02D);
                dev.almuddaththir.mex.util.MexParticles.ring(this.world, x, this.getPosY() + 0.2D, z,
                    net.minecraft.particles.ParticleTypes.CLOUD, 16, 2.4D);
                break;
            case "astral_engine":
                dev.almuddaththir.mex.util.MexParticles.trail(this.world, x, y, z, tx, ty, tz,
                    net.minecraft.particles.ParticleTypes.END_ROD, 14, 0.02D);
                break;
            case "rootbound":
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.HAPPY_VILLAGER, 20, 1.1D, 0.02D);
                break;
            case "ashen_tyrant":
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.FLAME, 24, 1.3D, 0.05D);
                dev.almuddaththir.mex.util.MexParticles.ring(this.world, x, this.getPosY() + 0.15D, z,
                    net.minecraft.particles.ParticleTypes.LARGE_SMOKE, 14, 2.8D);
                break;
            case "drowned_sovereign":
                dev.almuddaththir.mex.util.MexParticles.ring(this.world, tx, target.getPosY() + 0.2D, tz,
                    net.minecraft.particles.ParticleTypes.CLOUD, 20, 1.8D);
                break;
            case "rift_monarch":
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.PORTAL, 30, 1.2D, 0.06D);
                break;
            case "the_first_smith":
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.CRIT, 22, 1.1D, 0.10D);
                dev.almuddaththir.mex.util.MexParticles.burst(this.world, x, y, z,
                    net.minecraft.particles.ParticleTypes.FLAME, 12, 0.9D, 0.03D);
                break;
            default:
                break;
        }
    }

    private void shockwave(float damage, double radius) {
        for (PlayerEntity player : this.world.getEntitiesWithinAABB(PlayerEntity.class,
            this.getBoundingBox().grow(radius))) {
            player.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
            player.applyKnockback(0.8F, this.getPosX() - player.getPosX(),
                this.getPosZ() - player.getPosZ());
        }
        this.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2F, 0.6F);
        double x = this.getPosX();
        double y = this.getPosY() + 0.25D;
        double z = this.getPosZ();
        dev.almuddaththir.mex.util.MexParticles.ring(this.world, x, y, z,
            net.minecraft.particles.ParticleTypes.EXPLOSION, 8, radius * 0.75D);
        dev.almuddaththir.mex.util.MexParticles.ring(this.world, x, y + 0.35D, z,
            net.minecraft.particles.ParticleTypes.POOF, 20, radius);
        dev.almuddaththir.mex.util.MexParticles.ring(this.world, x, y + 0.1D, z,
            net.minecraft.particles.ParticleTypes.CLOUD, 16, radius * 0.5D);
    }

    private void summonMinions(int count) {
        for (int i = 0; i < count; i++) {
            MexCreatures.spawn(pickSummonArchetype(this.world.rand), this.world,
                this.getPosition().add(this.world.rand.nextInt(5) - 2, 0,
                    this.world.rand.nextInt(5) - 2));
        }
    }

    private void teleportNear(LivingEntity target) {
        double x = target.getPosX() + (this.world.rand.nextDouble() - 0.5D) * 6.0D;
        double z = target.getPosZ() + (this.world.rand.nextDouble() - 0.5D) * 6.0D;
        double oldX = this.getPosX();
        double oldY = this.getPosY() + this.getHeight() * 0.5D;
        double oldZ = this.getPosZ();
        this.setPosition(x, target.getPosY(), z);
        this.playSound(SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.0F, 0.7F);
        dev.almuddaththir.mex.util.MexParticles.trail(this.world, oldX, oldY, oldZ,
            x, target.getPosY() + this.getHeight() * 0.5D, z,
            net.minecraft.particles.ParticleTypes.PORTAL, 16, 0.03D);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        // Cap per-hit damage at 12% max health so no single strike can skip phases.
        float capped = Math.min(amount, this.getMaxHealth() * 0.12F);
        boolean result = super.attackEntityFrom(source, capped);
        if (result && source.getTrueSource() instanceof PlayerEntity) {
            this.bossInfo.addPlayer((net.minecraft.entity.player.ServerPlayerEntity) source.getTrueSource());
        }
        return result;
    }

    @Override
    public void addTrackingPlayer(net.minecraft.entity.player.ServerPlayerEntity player) {
        super.addTrackingPlayer(player);
        this.bossInfo.addPlayer(player);
    }

    @Override
    public void removeTrackingPlayer(net.minecraft.entity.player.ServerPlayerEntity player) {
        super.removeTrackingPlayer(player);
        this.bossInfo.removePlayer(player);
    }

    @Override
    public void writeAdditional(CompoundNBT compound) {
        super.writeAdditional(compound);
        compound.putInt("MexPhase", phaseIndex);
    }

    @Override
    public void readAdditional(CompoundNBT compound) {
        super.readAdditional(compound);
        phaseIndex = compound.getInt("MexPhase");
    }

    /** Phases are public data for the Codex and for boss-specific drops. */
    public int getPhaseIndex() {
        return phaseIndex;
    }
}
