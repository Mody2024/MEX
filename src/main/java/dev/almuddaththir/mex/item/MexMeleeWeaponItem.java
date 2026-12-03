package dev.almuddaththir.mex.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import dev.almuddaththir.mex.registry.MexEnchantments;
import dev.almuddaththir.mex.util.WeaponUtil;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attribute;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.IItemTier;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTier;
import net.minecraft.item.Rarity;
import net.minecraft.item.SwordItem;
import net.minecraft.item.UseAction;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import dev.almuddaththir.mex.weapon.CombatMath;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * The shared melee implementation for every MEX weapon family.
 *
 * <p>Gameplay behaviours are data-driven from {@link WeaponFamily} + {@link WeaponStats}:</p>
 * <ul>
 *   <li>Server-authoritative charged strike with a forward cone, per-family reach and arc.</li>
 *   <li>Armor penetration, stagger, crit/precision hits rolled on the logical server.</li>
 *   <li>Sprint momentum bonus, exhaustion, cooldowns, and durability wear.</li>
 *   <li>Lunge enchantment (I-III) providing a bounded forward burst for polearms.</li>
 * </ul>
 */
public class MexMeleeWeaponItem extends SwordItem {
    private static final UUID REACH_MODIFIER_UUID =
        UUID.fromString("a4f3f1b0-6a1c-4f2e-9a6d-1e0b0f0d7c11");

    private final WeaponFamily family;
    private final WeaponStats baseStats;

    public MexMeleeWeaponItem(WeaponFamily family, IItemTier tier, WeaponStats stats) {
        super(tier, (int) Math.round(stats.attackDamage - tier.getAttackDamage()),
            (float) stats.attackSpeedModifier(),
            new Properties().group(ItemGroup.COMBAT).maxStackSize(1)
                .rarity(rarityFor(stats)));
        this.family = family;
        this.baseStats = stats;
    }

    public WeaponFamily getFamily() {
        return family;
    }

    public WeaponStats getStats(ItemStack stack) {
        return baseStats;
    }

    public void applyStrikeModifiers(ItemStack stack, LivingEntity attacker) {
        // Hook for legendary subclasses.
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlotType slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> base = super.getAttributeModifiers(slot, stack);
        if (slot != EquipmentSlotType.MAINHAND) {
            return base;
        }
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.putAll(base);
        // MEX reach is a Forge attribute so spear-family weapons genuinely out-range swords.
        builder.put(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get(),
            new AttributeModifier(REACH_MODIFIER_UUID, "MEX weapon reach",
                baseStats.reach - 3.0D, AttributeModifier.Operation.ADDITION));
        return builder.build();
    }

    @Override
    public int getItemEnchantability() {
        return (int) Math.round(baseStats.enchantability);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (player.getCooldownTracker().hasCooldown(this)) {
            return ActionResult.resultFail(stack);
        }
        player.setActiveHand(hand);
        if (world.isRemote) {
            return ActionResult.resultConsume(stack);
        }
        return ActionResult.resultConsume(stack);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return family.isPolearm() ? UseAction.SPEAR : UseAction.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World world, LivingEntity user, int timeLeft) {
        if (world.isRemote || !(user instanceof PlayerEntity)) {
            return;
        }
        PlayerEntity player = (PlayerEntity) user;
        if (player.getCooldownTracker().hasCooldown(this)) {
            return;
        }
        int charged = Math.min(CombatMath.MAX_CHARGE_TICKS, getUseDuration(stack) - timeLeft);
        if (charged < CombatMath.MIN_CHARGE_TICKS) {
            return;
        }
        float charge = CombatMath.chargeFromTicks(charged);
        StrikeOutcome outcome = performStrike(player, world, stack, charge, false);
        player.getCooldownTracker().setCooldown(this, outcome.cooldown);
        if (outcome.damagedItem) {
            stack.damageItem(1, player, entity -> entity.sendBreakAnimation(player.getActiveHand()));
        }
    }

    /**
     * Resolves a full strike on the logical server.
     *
     * <p>This is the single place MEX melee damage is decided. MEX cancels the vanilla hit so
     * it can apply armour penetration and family behaviour, which means <em>every</em> vanilla
     * combat enchantment has to be applied here explicitly. The arithmetic lives in
     * {@link CombatMath}, which CI executes, so an enchantment cannot quietly become a no-op
     * again.</p>
     *
     * @param charge 0..1 charged power from the use animation
     * @param swingAttack true when this comes from a vanilla melee swing
     */
    public StrikeOutcome performStrike(PlayerEntity player, World world, ItemStack stack,
                                       float charge, boolean swingAttack) {
        WeaponStats stats = getStats(stack);
        if (swingAttack) {
            charge = Math.max(charge, 0.35F);
        }
        if (player.getCooledAttackStrength(0.5F) < 0.55F) {
            // Swinging before the weapon recovers is a weak tap, never a free extra hit.
            return new StrikeOutcome(false, CombatMath.hitCooldownFor(stats.cooldownTicks), false);
        }

        double horizontalSpeed = Math.sqrt(player.getMotion().x * player.getMotion().x
            + player.getMotion().z * player.getMotion().z);
        boolean elytraFlight = player.isElytraFlying();
        StrikeContext context = new StrikeContext(
            stack, player, charge,
            player.isInWater(),
            !player.isInWater() && player.isWet(),
            player.isSprinting(),
            !player.isOnGround() && player.getMotion().y < -0.08D,
            elytraFlight,
            horizontalSpeed,
            elytraFlight ? Math.max(0.0D, -player.getMotion().y) : 0.0D);

        double reach = CombatMath.reachFor(stats.reach, charge);
        float arcCos = (float) Math.cos(Math.toRadians(
            CombatMath.arcDegrees(family.getKnockback())));
        List<LivingEntity> targets = WeaponUtil.collectTargetsInCone(player, reach, arcCos);

        boolean hitAny = false;
        boolean elytraHit = false;
        LivingEntity firstHit = null;
        for (LivingEntity target : targets) {
            StrikeResult result = applyStrikeToTarget(player, target, stats, context);
            if (result.hit) {
                hitAny = true;
                elytraHit |= result.elytra;
                if (firstHit == null) {
                    firstHit = target;
                }
            }
        }

        double exhaustion = stats.exhaustion * (0.55D + 0.45D * charge)
            + (hitAny ? 0.0D : 0.05D)
            + (context.sprinting ? 0.10D : 0.0D)
            + (context.elytra ? 0.25D : 0.0D);
        player.addExhaustion((float) exhaustion);

        int lungeLevel = EnchantmentHelper.getEnchantmentLevel(MexEnchantments.LUNGE.get(), stack);
        if (lungeLevel > 0 && (hitAny || family.isPolearm())) {
            applyLunge(player, lungeLevel, charge, hitAny);
        } else if (hitAny && family.isPolearm() && !elytraFlight) {
            // A spear always nudges you along its own thrust; the lunge enchantment is the
            // *upgraded* version of that, not the requirement for it.
            applySmallDash(player, 0.12D + 0.08D * charge);
        }

        if (hitAny) {
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 0.9F, family.isPolearm() ? 0.85F : 1.0F);
            if (context.elytra) {
                world.playSound(null, player.getPosition(),
                    SoundEvents.ITEM_TRIDENT_RIPTIDE_3, SoundCategory.PLAYERS, 0.8F, 1.2F);
            }
            if (player instanceof net.minecraft.entity.player.ServerPlayerEntity && firstHit != null) {
                ((net.minecraft.entity.player.ServerPlayerEntity) player).onCriticalHit(firstHit);
            }
        } else {
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                SoundCategory.PLAYERS, 0.45F, 1.3F);
        }

        // The vanilla cooldown tracker also has to know, or the client's attack indicator
        // lies about when the next swing is ready.
        player.resetCooldown();
        int cooldown = stats.cooldownTicks;
        if (elytraHit) {
            cooldown = Math.max(cooldown, CombatMath.ELYTRA_COOLDOWN_TICKS);
        }
        return new StrikeOutcome(hitAny, cooldown, hitAny);
    }

    /**
     * Per-strike state that every target shares: enchantment levels, movement context and the
     * player's position at the moment of the hit.
     */
    private static final class StrikeContext {
        final ItemStack stack;
        final PlayerEntity player;
        final float charge;
        final boolean inWater;
        final boolean inRain;
        final boolean sprinting;
        final boolean falling;
        final boolean elytra;
        final double horizontalSpeed;
        final double diveRate;
        final int sharpness;
        final int smite;
        final int bane;
        final int fireAspect;
        final int knockbackLevel;
        final int piercing;
        final int momentum;
        final int tidal;
        final int counter;
        final int skydive;
        final int ticksSinceHurt;

        StrikeContext(ItemStack stack, PlayerEntity player, float charge, boolean inWater,
                      boolean inRain, boolean sprinting, boolean falling, boolean elytra,
                      double horizontalSpeed, double diveRate) {
            this.stack = stack;
            this.player = player;
            this.charge = charge;
            this.inWater = inWater;
            this.inRain = inRain;
            this.sprinting = sprinting;
            this.falling = falling;
            this.elytra = elytra;
            this.horizontalSpeed = horizontalSpeed;
            this.diveRate = diveRate;
            this.sharpness = level(stack, net.minecraft.enchantment.Enchantments.SHARPNESS);
            this.smite = level(stack, net.minecraft.enchantment.Enchantments.SMITE);
            this.bane = level(stack, net.minecraft.enchantment.Enchantments.BANE_OF_ARTHROPODS);
            this.fireAspect = level(stack, net.minecraft.enchantment.Enchantments.FIRE_ASPECT);
            this.knockbackLevel = level(stack, net.minecraft.enchantment.Enchantments.KNOCKBACK);
            this.piercing = level(stack, MexEnchantments.PIERCING.get());
            this.momentum = level(stack, MexEnchantments.MOMENTUM.get());
            this.tidal = level(stack, MexEnchantments.TIDAL.get());
            this.counter = level(stack, MexEnchantments.COUNTER.get());
            this.skydive = level(stack, MexEnchantments.SKYDIVE.get());
            this.ticksSinceHurt = dev.almuddaththir.mex.util.HurtTracker.ageTicks(player,
                player.world.getGameTime());
        }

        private static int level(ItemStack stack, net.minecraft.enchantment.Enchantment enchantment) {
            return enchantment == null ? 0 : EnchantmentHelper.getEnchantmentLevel(enchantment, stack);
        }
    }

    /** Outcome of one target's hit, including whether the elytra dive bonus applied. */
    private static final class StrikeResult {
        final boolean hit;
        final boolean elytra;

        StrikeResult(boolean hit, boolean elytra) {
            this.hit = hit;
            this.elytra = elytra;
        }
    }

    private StrikeResult applyStrikeToTarget(PlayerEntity player, LivingEntity target,
                                             WeaponStats stats, StrikeContext context) {
        Vector3d look = player.getLookVec();
        double dx = target.getPosX() - player.getPosX();
        double dz = target.getPosZ() - player.getPosZ();
        double flat = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
        double dot = (dx * look.x + dz * look.z) / flat;

        boolean precision = dot > 0.94D && context.charge > 0.75F;
        boolean crit = precision || player.world.rand.nextFloat() < stats.critChance;

        double damage = stats.attackDamage * CombatMath.chargeFactor(context.charge);
        // Sprint momentum is a real bonus, soft-capped so a sprint-jump cannot multiply it.
        damage += CombatMath.sprintBonus(context.horizontalSpeed) * (context.sprinting ? 1.0D : 0.0D);
        if (context.falling && !context.elytra) {
            damage *= 1.10D;
        }
        if (crit) {
            damage *= 1.45D;
        }

        boolean undead = target.getCreatureAttribute() == net.minecraft.entity.CreatureAttribute.UNDEAD;
        boolean arthropod = target.getCreatureAttribute()
            == net.minecraft.entity.CreatureAttribute.ARTHROPOD;
        damage += CombatMath.enchantmentDamageBonus(context.sharpness, context.smite,
            context.bane, undead, arthropod);
        damage += CombatMath.momentumBonus(context.horizontalSpeed, context.momentum,
            context.charge);
        damage += CombatMath.tidalBonus(context.tidal, context.inWater, context.inRain);
        damage += CombatMath.counterBonus(context.ticksSinceHurt, context.counter, context.charge);

        boolean elytra = context.elytra
            && CombatMath.isElytraWorthBonus(context.horizontalSpeed, context.diveRate);
        if (elytra) {
            damage *= CombatMath.elytraMultiplier(context.horizontalSpeed, context.diveRate,
                context.skydive, context.charge);
            damage += CombatMath.elytraFlatBonus(context.horizontalSpeed, context.diveRate,
                context.skydive, context.charge);
        }

        damage *= dev.almuddaththir.mex.MexConfig.COMMON.weaponDamageScale.get();

        double armorPen = CombatMath.armorPenetration(stats.armorPenetration, context.piercing);
        float knockback = family.getKnockback() * 0.4F
            + CombatMath.knockbackFromLevel(context.knockbackLevel) * 0.5F;

        WeaponUtil.StrikeResult result = WeaponUtil.applyWeaponDamage(
            player, target, (float) damage, armorPen, stats.stagger,
            (float) stats.attackDamage, knockback, player.world.rand);
        if (!result.applied) {
            return new StrikeResult(false, false);
        }

        if (context.fireAspect > 1 && !target.isBurning()) {
            // Vanilla lights the target on the swing tick and then for four seconds per
            // level once the hit resolves; MEX does the whole burn here.
            target.setFire(CombatMath.fireAspectSeconds(context.fireAspect));
        }
        if (undead && context.smite > 0) {
            // Vanilla Smite also staggers undead visually via the damage tick; the extra
            // impulse here keeps the fantasy readable without adding damage.
            target.setMotion(target.getMotion().add(0.0D, 0.06D, 0.0D));
        }
        if (result.finalDamage > 0.0F) {
            // Windup lives in the impulse, extra push in the velocity: applying both the same
            // way double-counted the knockback on every hit.
            double push = (0.10D + 0.18D * context.charge) * stats.weight;
            target.setMotion(target.getMotion().add(
                look.x * push, 0.05D + 0.04D * context.charge, look.z * push));
            target.velocityChanged = true;
        }
        applyStrikeModifiers(context.stack, player);
        return new StrikeResult(true, elytra);
    }

    private void applyLunge(PlayerEntity player, int level, float charge, boolean hitAny) {
        if (!dev.almuddaththir.mex.MexConfig.COMMON.lungeEnabled.get()) {
            return;
        }
        Vector3d forward = player.getLookVec();
        double propulsion = 0.30D + 0.18D * level + 0.16D * charge;
        if (!hitAny) {
            propulsion *= 0.55D;
        }
        Vector3d current = player.getMotion();
        double x = current.x + forward.x * propulsion;
        double z = current.z + forward.z * propulsion;
        double horizontal = Math.sqrt(x * x + z * z);
        double cap = 1.05D + 0.14D * level;
        if (horizontal > cap) {
            x = x / horizontal * cap;
            z = z / horizontal * cap;
        }
        double y = current.y;
        if (player.isOnGround()) {
            y = Math.max(y, 0.13D + 0.05D * level);
        }
        player.setMotion(x, y, z);
        player.velocityChanged = true;
        // Landing hard still costs stamina so lunging is not free movement.
        player.addExhaustion(0.12F * level);
    }

    private void applySmallDash(PlayerEntity player, double strength) {
        if (!player.isOnGround()) {
            return;
        }
        Vector3d forward = player.getLookVec();
        Vector3d current = player.getMotion();
        player.setMotion(current.x + forward.x * strength, current.y, current.z + forward.z * strength);
        player.velocityChanged = true;
    }

    @Override
    public boolean hitEntity(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // The strike is resolved once, server-side, by performStrike; this method must not
        // deal damage as well. Returning true only tells vanilla "the swing connected", which
        // is what drives the hit sound and the client's arm animation.
        return true;
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World world, net.minecraft.block.BlockState state,
                                    net.minecraft.util.math.BlockPos pos, LivingEntity entity) {
        if (state.getBlockHardness(world, pos) > 0.3F) {
            stack.damageItem(2, entity, e -> e.sendBreakAnimation(EquipmentSlotType.MAINHAND));
        }
        return true;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, net.minecraft.enchantment.Enchantment enchantment) {
        return enchantment.type.canEnchantItem(this) || super.canApplyAtEnchantingTable(stack, enchantment);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<ITextComponent> tooltip, ITooltipFlag flag) {
        tooltip.add(new TranslationTextComponent(family.getTranslationKey()).mergeStyle(TextFormatting.GRAY));
        tooltip.add(statLine("tooltip.mex.damage", String.format("%.1f", baseStats.attackDamage)));
        tooltip.add(statLine("tooltip.mex.speed", String.format("%.2f", baseStats.attackSpeed)));
        tooltip.add(statLine("tooltip.mex.reach", String.format("%.2f", baseStats.reach)));
        tooltip.add(statLine("tooltip.mex.weight", String.format("%.2f", baseStats.weight)));
        tooltip.add(statLine("tooltip.mex.armor_pen", String.format("%.0f%%", baseStats.armorPenetration * 100.0D)));
        dev.almuddaththir.mex.weapon.WeaponUpgrade.describe(stack, tooltip);
        if (stack.hasTag() && stack.getTag().contains("MexQuality")) {
            int quality = stack.getTag().getInt("MexQuality");
            tooltip.add(new TranslationTextComponent("tooltip.mex.quality",
                new StringTextComponent(String.valueOf(quality)))
                .mergeStyle(quality >= 90 ? TextFormatting.AQUA
                    : quality >= 70 ? TextFormatting.GREEN : TextFormatting.YELLOW));
        }
        super.addInformation(stack, world, tooltip, flag);
    }

    private static ITextComponent statLine(String key, String value) {
        return new TranslationTextComponent(key, new StringTextComponent(value))
            .mergeStyle(TextFormatting.DARK_GRAY);
    }

    private static Rarity rarityFor(WeaponStats stats) {
        if (stats.attackDamage >= 15.0D) {
            return Rarity.EPIC;
        }
        if (stats.attackDamage >= 10.0D) {
            return Rarity.RARE;
        }
        return Rarity.COMMON;
    }

    /** Result of a strike resolution, used by the caller to book-keep cooldowns. */
    public static final class StrikeOutcome {
        public final boolean hit;
        public final int cooldown;
        public final boolean damagedItem;

        public StrikeOutcome(boolean hit, int cooldown, boolean damagedItem) {
            this.hit = hit;
            this.cooldown = cooldown;
            this.damagedItem = damagedItem;
        }
    }

    /** Shared tier helper so MEX weapons expose a sensible vanilla tier. */
    public static IItemTier tierFor(dev.almuddaththir.mex.material.MexMaterial material) {
        switch (material) {
            case WOOD:
            case FLINT:
                return ItemTier.WOOD;
            case STONE:
            case COPPER:
            case BRONZE:
                return ItemTier.STONE;
            case IRON:
            case STEEL:
                return ItemTier.IRON;
            case GOLD:
                return ItemTier.GOLD;
            case DIAMOND:
                return ItemTier.DIAMOND;
            case NETHERITE:
            case AETHER:
                return ItemTier.NETHERITE;
            default:
                return ItemTier.IRON;
        }
    }

    @SuppressWarnings("unused")
    private static CompoundNBT ensureTag(ItemStack stack) {
        return stack.getOrCreateTag();
    }
}
