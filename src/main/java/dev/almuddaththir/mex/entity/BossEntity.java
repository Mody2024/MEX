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
    /** Ticks left on the current ability's wind-up; 0 when nothing is winding up. */
    private int telegraphTicks;
    /** Phase index that will resolve when the wind-up ends. */
    private int pendingPhase = -1;
    /** True once the boss has woken, so it can signal the arena. */
    private boolean awakened;
    private final java.util.Set<java.util.UUID> contributors = new java.util.LinkedHashSet<>();

    public BossEntity(EntityType<? extends MexCreatureEntity> type, World world, String archetypeId) {
        super(type, world, archetypeId);
        this.setCustomName(getBossName());
        this.setCustomNameVisible(true);
        this.bossInfo.setVisible(dev.almuddaththir.mex.MexConfig.CLIENT.bossBars.get());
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
        if (!awakened) {
            awaken();
        }
        if (dev.almuddaththir.mex.MexConfig.CLIENT.bossBars.get()) {
            this.bossInfo.setPercent(this.getHealth() / this.getMaxHealth());
        }
        if (mechanicCooldown > 0) {
            mechanicCooldown--;
        }
        if (telegraphTicks > 0) {
            telegraphTicks--;
            if (telegraphTicks % 5 == 0) {
                showTelegraph();
            }
            if (telegraphTicks == 0 && pendingPhase >= 0) {
                int phase = pendingPhase;
                pendingPhase = -1;
                resolveMechanic(phase);
            }
            return;
        }
        updatePhase();
    }

    /**
     * First tick: announce the fight so players are not ambushed by a silent boss that had
     * already been ticking in a loaded chunk.
     */
    private void awaken() {
        awakened = true;
        MobArchetype archetype = getArchetype();
        if (archetype == null) {
            return;
        }
        this.playSound(SoundEvents.ENTITY_WITHER_SPAWN, 1.4F, 0.6F);
        if (this.world instanceof net.minecraft.world.server.ServerWorld) {
            ((net.minecraft.world.server.ServerWorld) this.world).spawnParticle(
                net.minecraft.particles.ParticleTypes.SOUL_FIRE_FLAME,
                this.getPosX(), this.getPosY() + 1.0D, this.getPosZ(), 40, 1.2D, 1.2D, 1.2D, 0.02D);
        }
        // Seeing a boss for the first time is what records it in the Codex; the unlock is
        // per player, and CodexProgress sends the sync packet itself.
        for (PlayerEntity nearby : this.world.getEntitiesWithinAABB(PlayerEntity.class,
                this.getBoundingBox().grow(24.0D))) {
            dev.almuddaththir.mex.codex.CodexProgress.unlock(nearby, "boss_" + archetype.id);
        }
    }

    /**
     * Warms the ability up instead of firing it instantly.
     *
     * <p>The wind-up is the readable part of the fight: the boss stops and shows where the
     * attack will land, then the effect resolves. A hit that lands during the wind-up still
     * counts; it does not cancel the ability, which keeps bosses threatening without making
     * them unstoppable.</p>
     */
    private void beginTelegraph(int phase) {
        BossTelegraph.Profile profile = BossTelegraph.profile(
            getArchetype() == null ? "" : getArchetype().id, phase);
        this.telegraphTicks = profile.windupTicks;
        this.pendingPhase = phase;
        this.mechanicCooldown = profile.cooldownTicks;
        net.minecraft.util.SoundEvent sound = net.minecraftforge.registries.ForgeRegistries
            .SOUND_EVENTS.getValue(new net.minecraft.util.ResourceLocation(profile.sound));
        if (sound != null) {
            this.playSound(sound, 1.1F, 0.8F);
        }
        showTelegraph();
    }

    /** Visible warning: a particle ring at the ability's real radius. */
    private void showTelegraph() {
        if (!(this.world instanceof net.minecraft.world.server.ServerWorld)) {
            return;
        }
        BossTelegraph.Profile profile = BossTelegraph.profile(
            getArchetype() == null ? "" : getArchetype().id, Math.max(0, pendingPhase));
        net.minecraft.particles.IParticleData data = particleFor(profile.particle);
        if (data == null) {
            return;
        }
        net.minecraft.world.server.ServerWorld server =
            (net.minecraft.world.server.ServerWorld) this.world;
        // A ring on the ground plus a column at the centre reads at a glance and costs 40
        // particles, which is negligible next to a single vanilla explosion.
        for (int i = 0; i < 24; i++) {
            double angle = (Math.PI * 2.0D * i) / 24.0D;
            double x = this.getPosX() + Math.cos(angle) * profile.radius;
            double z = this.getPosZ() + Math.sin(angle) * profile.radius;
            server.spawnParticle(data, x, this.getPosY() + 0.15D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        for (int i = 0; i < 16; i++) {
            server.spawnParticle(data, this.getPosX(), this.getPosY() + 0.2D + i * 0.25D,
                this.getPosZ(), 1, 0.05D, 0.0D, 0.05D, 0.0D);
        }
    }

    private static net.minecraft.particles.IParticleData particleFor(String name) {
        switch (name) {
            // BLOCK is a ParticleType, not IParticleData: it needs a BlockState argument, so
            // a smoke puff stands in for it rather than special-casing every caller.
            case "block": return net.minecraft.particles.ParticleTypes.LARGE_SMOKE;
            case "explosion": return net.minecraft.particles.ParticleTypes.EXPLOSION;
            case "smoke": return net.minecraft.particles.ParticleTypes.LARGE_SMOKE;
            case "end_rod": return net.minecraft.particles.ParticleTypes.END_ROD;
            case "composter": return net.minecraft.particles.ParticleTypes.COMPOSTER;
            case "heart": return net.minecraft.particles.ParticleTypes.HEART;
            case "flame": return net.minecraft.particles.ParticleTypes.FLAME;
            case "crit": return net.minecraft.particles.ParticleTypes.CRIT;
            case "bubble": return net.minecraft.particles.ParticleTypes.BUBBLE;
            case "portal": return net.minecraft.particles.ParticleTypes.PORTAL;
            case "reverse_portal": return net.minecraft.particles.ParticleTypes.REVERSE_PORTAL;
            case "lava": return net.minecraft.particles.ParticleTypes.LAVA;
            case "soul_fire_flame": return net.minecraft.particles.ParticleTypes.SOUL_FIRE_FLAME;
            default: return null;
        }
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
        // Phase 0 opens with a slam after a full wind-up, so a player who walks in always
        // has one readable beat before the boss does anything.
        if (mechanicCooldown == 0 && this.getAttackTarget() != null) {
            beginTelegraph(phaseIndex);
        }
    }

    /** Resolves a wound-up ability. Called once the telegraph finishes. */
    private void resolveMechanic(int phase) {
        MobArchetype archetype = getArchetype();
        if (archetype == null) {
            return;
        }
        if (!isAlive() || this.getHealth() <= 0.0F) {
            // A boss killed during its own wind-up must not land its ability from the grave.
            return;
        }
        LivingEntity target = this.getAttackTarget();
        if (target == null) {
            return;
        }
        runMechanic(archetype.id, phase);
    }

    private void runMechanic(String id, int phase) {
        LivingEntity target = this.getAttackTarget();
        if (target == null) {
            return;
        }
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

    private void shockwave(float damage, double radius) {
        for (PlayerEntity player : this.world.getEntitiesWithinAABB(PlayerEntity.class,
            this.getBoundingBox().grow(radius))) {
            player.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
            player.applyKnockback(0.8F, this.getPosX() - player.getPosX(),
                this.getPosZ() - player.getPosZ());
        }
        this.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2F, 0.6F);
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
        this.setPosition(x, target.getPosY(), z);
        this.playSound(SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.0F, 0.7F);
    }

    /**
     * Boss rewards are personal: every non-spectating player who stayed within the
     * encounter area receives their own archetype reward instead of competing for
     * one shared ground drop. Lootr remains responsible for personal dungeon chests.
     */
    @Override
    protected void dropSpecialItems(DamageSource source, int looting, boolean recentlyHit) {
        MobArchetype archetype = getArchetype();
        if (archetype == null || archetype.dropItemId == null || archetype.dropItemId.isEmpty()) {
            return;
        }
        net.minecraft.util.ResourceLocation id = new net.minecraft.util.ResourceLocation(archetype.dropItemId);
        net.minecraft.item.Item reward = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id);
        if (reward == null || reward == net.minecraft.item.Items.AIR) {
            return;
        }
        java.util.List<PlayerEntity> recipients = new java.util.ArrayList<>();
        for (java.util.UUID contributorId : contributors) {
            PlayerEntity player = this.world.getPlayerByUuid(contributorId);
            if (player != null && !player.isSpectator() && !player.isCreative()) {
                recipients.add(player);
            }
        }
        if (recipients.isEmpty() && source.getTrueSource() instanceof PlayerEntity) {
            PlayerEntity killer = (PlayerEntity) source.getTrueSource();
            if (!killer.isSpectator() && !killer.isCreative()) recipients.add(killer);
        }
        if (recipients.isEmpty()) return;
        int base = archetype.dropMin + this.world.rand.nextInt(
            Math.max(1, archetype.dropMax - archetype.dropMin + 1));
        int count = Math.min(64, base + Math.max(0, looting));
        for (PlayerEntity player : recipients) {
            net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(reward, count);
            if (!player.inventory.addItemStackToInventory(stack)) {
                player.dropItem(stack, false);
            }
        }
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        // Cap per-hit damage at 12% max health so no single strike can skip phases.
        float capped = Math.min(amount, this.getMaxHealth() * 0.12F);
        boolean result = super.attackEntityFrom(source, capped);
        if (result && !this.world.isRemote) {
            net.minecraft.entity.Entity trueSource = source.getTrueSource();
            net.minecraft.entity.player.PlayerEntity playerAttacker = null;
            if (trueSource instanceof net.minecraft.entity.player.PlayerEntity) {
                playerAttacker = (net.minecraft.entity.player.PlayerEntity) trueSource;
            } else if (trueSource instanceof net.minecraft.entity.projectile.ProjectileEntity) {
                net.minecraft.entity.Entity shooter =
                    ((net.minecraft.entity.projectile.ProjectileEntity) trueSource).getShooter();
                if (shooter instanceof net.minecraft.entity.player.PlayerEntity) {
                    playerAttacker = (net.minecraft.entity.player.PlayerEntity) shooter;
                }
            }
            if (playerAttacker instanceof net.minecraft.entity.player.ServerPlayerEntity) {
                net.minecraft.entity.player.ServerPlayerEntity attacker =
                    (net.minecraft.entity.player.ServerPlayerEntity) playerAttacker;
                contributors.add(attacker.getUniqueID());
                this.bossInfo.addPlayer(attacker);
            }
        }
        return result;
    }

    @Override
    public void addTrackingPlayer(net.minecraft.entity.player.ServerPlayerEntity player) {
        super.addTrackingPlayer(player);
        this.bossInfo.addPlayer(player);
        // Merely receiving the boss-bar packet is not participation. Contributors
        // are recorded only when a player's melee hit or projectile damages the boss.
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
        net.minecraft.nbt.ListNBT contributorList = new net.minecraft.nbt.ListNBT();
        for (java.util.UUID id : contributors) {
            net.minecraft.nbt.CompoundNBT entry = new net.minecraft.nbt.CompoundNBT();
            entry.putUniqueId("Id", id);
            contributorList.add(entry);
        }
        compound.put("MexContributors", contributorList);
    }

    @Override
    public void readAdditional(CompoundNBT compound) {
        super.readAdditional(compound);
        phaseIndex = compound.getInt("MexPhase");
        contributors.clear();
        net.minecraft.nbt.ListNBT contributorList = compound.getList("MexContributors", 10);
        for (int i = 0; i < contributorList.size(); i++) {
            net.minecraft.nbt.CompoundNBT entry = contributorList.getCompound(i);
            if (entry.hasUniqueId("Id")) contributors.add(entry.getUniqueId("Id"));
        }
    }

    /** UUIDs of players who have dealt damage during this encounter. */
    public java.util.Set<java.util.UUID> getContributors() {
        return java.util.Collections.unmodifiableSet(contributors);
    }

    /** Phases are public data for the Codex and for boss-specific drops. */
    public int getPhaseIndex() {
        return phaseIndex;
    }
}
