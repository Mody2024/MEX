package dev.almuddaththir.mex.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import dev.almuddaththir.mex.registry.MexEnchantments;
import dev.almuddaththir.mex.util.WeaponUtil;
import dev.almuddaththir.mex.weapon.WeaponMastery;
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
import net.minecraft.util.math.MathHelper;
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
    private static final int MIN_CHARGE_TICKS = 5;
    private static final int MAX_CHARGE_TICKS = 22;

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

    /**
     * Stats for this specific stack. Assembled and tempered weapons carry a quality
     * tag, and that quality scales damage, reach, armour penetration and stagger, so
     * the forging loop changes how a weapon fights instead of only how it looks.
     */
    public WeaponStats getStats(ItemStack stack) {
        if (stack == null || !stack.hasTag()) {
            return baseStats;
        }
        CompoundNBT tag = stack.getTag();
        int quality = tag.contains("MexQuality") ? tag.getInt("MexQuality") : -1;
        if (quality < 0) {
            return baseStats;
        }
        double qualityScale = 0.85D + 0.30D * (quality / 100.0D);
        double storedDamage = tag.contains("MexDamage") ? tag.getDouble("MexDamage") : 0.0D;
        double storedReach = tag.contains("MexReach") ? tag.getDouble("MexReach") : 0.0D;
        double damage = (storedDamage > 0.0D ? storedDamage : baseStats.attackDamage) * qualityScale;
        double reach = storedReach > 0.0D ? storedReach : baseStats.reach;
        return new WeaponStats(damage, baseStats.attackSpeed, reach, baseStats.weight,
            Math.min(0.95D, baseStats.armorPenetration * qualityScale),
            baseStats.stagger * qualityScale, baseStats.critChance, baseStats.maxDurability,
            baseStats.enchantability, baseStats.cooldownTicks, baseStats.exhaustion);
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
                getStats(stack).reach - 3.0D, AttributeModifier.Operation.ADDITION));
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
        int charged = Math.min(MAX_CHARGE_TICKS, getUseDuration(stack) - timeLeft);
        if (charged < MIN_CHARGE_TICKS) {
            return;
        }
        float charge = MathHelper.clamp((charged - MIN_CHARGE_TICKS)
            / (float) (MAX_CHARGE_TICKS - MIN_CHARGE_TICKS), 0.0F, 1.0F);
        StrikeOutcome outcome = performStrike(player, world, stack, charge, false);
        player.getCooldownTracker().setCooldown(this, outcome.cooldown);
        if (outcome.damagedItem) {
            stack.damageItem(1, player, entity -> entity.sendBreakAnimation(player.getActiveHand()));
        }
    }

    /**
     * Resolves a full strike on the logical server.
     *
     * @param charge 0..1 charged power from the use animation
     * @param swingAttack true when this comes from a vanilla melee swing
     */
    public StrikeOutcome performStrike(PlayerEntity player, World world, ItemStack stack,
                                       float charge, boolean swingAttack) {
        return performStrike(player, world, stack, charge, swingAttack, null);
    }

    /**
     * Resolves a strike on the logical server.
     *
     * @param charge 0..1 charged power from the use animation
     * @param swingAttack true when this comes from a vanilla melee swing
     * @param fallbackTarget the entity vanilla aimed at, used when the forward cone
     *        misses it (a swing should never silently do nothing)
     */
    public StrikeOutcome performStrike(PlayerEntity player, World world, ItemStack stack,
                                       float charge, boolean swingAttack,
                                       @Nullable LivingEntity fallbackTarget) {
        WeaponStats stats = getStats(stack);
        float swingMomentum = 1.0F;
        if (player.isSprinting()) {
            swingMomentum += 0.22F;
            player.addExhaustion(0.10F);
        }
        if (!player.isOnGround() && player.getMotion().y < -0.08D) {
            swingMomentum += 0.10F; // falling strike
        }
        if (swingAttack) {
            charge = Math.max(charge, 0.35F);
        }

        int mastery = WeaponMastery.getLevel(player, family);
        float cooldownScalar = player.getCooledAttackStrength(0.5F);
        if (cooldownScalar < 0.55F) {
            return new StrikeOutcome(false, scaledCooldown(stats, mastery, 2), false);
        }

        double reach = stats.reach + (charge * 0.55D);
        float arcCos = (float) Math.cos(Math.toRadians(28.0D + family.getKnockback() * 18.0D));
        List<LivingEntity> targets = WeaponUtil.collectTargetsInCone(player, reach, arcCos);
        boolean hitAny = false;
        for (LivingEntity target : targets) {
            applyStrikeToTarget(player, target, stats, charge, swingMomentum);
            hitAny = true;
        }
        if (!hitAny && fallbackTarget != null && fallbackTarget.isAlive()
            && player.canAttack(fallbackTarget)
            && player.getDistanceSq(fallbackTarget) <= reach * reach * 1.2D) {
            applyStrikeToTarget(player, fallbackTarget, stats, charge, swingMomentum);
            targets = java.util.Collections.singletonList(fallbackTarget);
            hitAny = true;
        }
        // No creature in the arc: a Combat Testing Dummy in the cone takes the hit instead,
        // through the same roll as a real strike so the meter reads what the weapon does.
        boolean dummyHit = false;
        if (!hitAny) {
            dev.almuddaththir.mex.machine.TileDummy dummy =
                dev.almuddaththir.mex.machine.TileDummy.findInCone(player, reach + 0.6D, arcCos);
            if (dummy != null) {
                DamageRoll roll = rollDamage(player, stats, charge, swingMomentum,
                    dev.almuddaththir.mex.machine.TileDummy.aimDot(player, dummy.getPos()));
                dummy.recordStrike(player, stack, roll.damage, roll.crit);
                hitAny = true;
                dummyHit = true;
            }
        }

        // Visual feedback: a sweep arc along the reach, sparks on everything struck.
        // Density comes from mex-common.toml so weak machines can switch it off.
        net.minecraft.util.math.vector.Vector3d strikeLook = player.getLookVec();
        double originX = player.getPosX();
        double originY = player.getPosY() + player.getEyeHeight() * 0.75D;
        double originZ = player.getPosZ();
        dev.almuddaththir.mex.util.MexParticles.trail(world, originX, originY, originZ,
            originX + strikeLook.x * reach, originY + strikeLook.y * reach * 0.35D,
            originZ + strikeLook.z * reach,
            net.minecraft.particles.ParticleTypes.SWEEP_ATTACK, hitAny ? 7 : 3, 0.01D);
        if (family.getArmorPenetration() > 1.2F) {
            // Heavy weapons telegraph their armour penetration with a denser arc.
            dev.almuddaththir.mex.util.MexParticles.trail(world, originX, originY, originZ,
                originX + strikeLook.x * reach, originY, originZ + strikeLook.z * reach,
                net.minecraft.particles.ParticleTypes.CRIT, 5, 0.02D);
        }
        for (LivingEntity target : targets) {
            dev.almuddaththir.mex.util.MexParticles.burst(world,
                target.getPosX(), target.getPosY() + target.getHeight() * 0.55D, target.getPosZ(),
                net.minecraft.particles.ParticleTypes.CRIT, 6, 0.35D, 0.14D);
        }

        double exhaustion = stats.exhaustion * (0.55D + 0.45D * charge) + (hitAny ? 0.0D : 0.05D);
        player.addExhaustion((float) (exhaustion
            * WeaponMastery.exhaustionMultiplier(mastery)));
        if (hitAny) {
            // Practising on the dummy teaches mastery at a trickle, so it cannot be farmed.
            WeaponMastery.award(player, family, dummyHit ? 1 : 3 + (int) Math.round(charge * 4.0F));
        }

        int lungeLevel = EnchantmentHelper.getEnchantmentLevel(MexEnchantments.LUNGE.get(), stack);
        if (lungeLevel > 0 && (hitAny || family.isPolearm())) {
            applyLunge(player, lungeLevel, charge, hitAny && !dummyHit);
        } else if (hitAny && !dummyHit && family.isPolearm()) {
            applySmallDash(player, 0.12D + 0.08D * charge);
        }

        if (hitAny) {
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 0.9F, family.isPolearm() ? 0.85F : 1.0F);
        } else {
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                SoundCategory.PLAYERS, 0.45F, 1.3F);
        }
        return new StrikeOutcome(hitAny, scaledCooldown(stats, mastery, 1), hitAny);
    }

    private static int scaledCooldown(WeaponStats stats, int mastery, int divisor) {
        int ticks = divisor <= 1 ? stats.cooldownTicks : Math.max(1, stats.cooldownTicks / divisor);
        return Math.max(2, Math.round(ticks * WeaponMastery.cooldownMultiplier(mastery)));
    }

    /**
     * Dual wielding: a one-handed MEX weapon in the off hand follows up a main-hand
     * strike with a faster, weaker blow of its own. Two-handed families never get an
     * off-hand follow-up, and an off-hand strike never triggers another one.
     */
    public StrikeOutcome performOffHandStrike(PlayerEntity player, World world, ItemStack offHand,
                                              @Nullable LivingEntity intended) {
        if (!(offHand.getItem() instanceof MexMeleeWeaponItem) || family.isTwoHanded()) {
            return new StrikeOutcome(false, 0, false);
        }
        MexMeleeWeaponItem offWeapon = (MexMeleeWeaponItem) offHand.getItem();
        if (offWeapon.family.isTwoHanded() || offWeapon.family.isThrown()) {
            return new StrikeOutcome(false, 0, false);
        }
        if (player.getCooldownTracker().hasCooldown(offWeapon)) {
            return new StrikeOutcome(false, 0, false);
        }
        WeaponStats stats = offWeapon.getStats(offHand);
        double reach = stats.reach + 0.2D;
        float arcCos = (float) Math.cos(Math.toRadians(30.0D));
        List<LivingEntity> targets = WeaponUtil.collectTargetsInCone(player, reach, arcCos);
        if (targets.isEmpty() && intended != null && intended.isAlive()
            && player.getDistanceSq(intended) <= reach * reach * 1.2D) {
            targets = java.util.Collections.singletonList(intended);
        }
        boolean hitAny = false;
        for (LivingEntity target : targets) {
            float damage = (float) (stats.attackDamage * 0.40D)
                * WeaponMastery.damageMultiplier(WeaponMastery.getLevel(player, offWeapon.family));
            WeaponUtil.applyWeaponDamage(player, target, damage, stats.armorPenetration * 0.8D,
                stats.stagger * 0.6D, (float) stats.attackDamage, family.getKnockback() * 0.4F,
                player.world.rand);
            hitAny = true;
        }
        int mastery = WeaponMastery.getLevel(player, offWeapon.family);
        if (hitAny) {
            WeaponMastery.award(player, offWeapon.family, 2);
            offHand.damageItem(1, player,
                entity -> entity.sendBreakAnimation(net.minecraft.inventory.EquipmentSlotType.OFFHAND));
        }
        return new StrikeOutcome(hitAny, scaledCooldown(stats, mastery, 2), hitAny);
    }

    /**
     * The damage roll every MEX hit shares: charge curve, sprint/fall momentum, the config
     * scale and the player's mastery for this family, with a precision hit (aim within a few
     * degrees of the target at high charge) forcing a critical.
     *
     * @param aimDot cosine between the horizontal look vector and the direction to the target
     */
    private DamageRoll rollDamage(PlayerEntity player, WeaponStats stats, float charge,
                                  float momentum, double aimDot) {
        boolean precision = aimDot > 0.94D && charge > 0.75F;
        boolean crit = precision || player.world.rand.nextFloat() < stats.critChance;
        float damage = (float) (stats.attackDamage * (0.72F + 0.48F * charge) * momentum
            * dev.almuddaththir.mex.MexConfig.COMMON.weaponDamageScale.get()
            * WeaponMastery.damageMultiplier(WeaponMastery.getLevel(player, family)));
        if (crit) {
            damage *= 1.45F;
        }
        return new DamageRoll(damage, crit);
    }

    private void applyStrikeToTarget(PlayerEntity player, LivingEntity target, WeaponStats stats,
                                     float charge, float momentum) {
        double dx = target.getPosX() - player.getPosX();
        double dz = target.getPosZ() - player.getPosZ();
        Vector3d look = player.getLookVec();
        double dot = (dx * look.x + dz * look.z) / Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));

        DamageRoll roll = rollDamage(player, stats, charge, momentum, dot);
        float damage = roll.damage;
        damage += applyMomentumBonus(player, target);

        damage = applyRuneEffects(player.getHeldItemMainhand(), target, damage);

        WeaponUtil.StrikeResult result = WeaponUtil.applyWeaponDamage(
            player, target, damage, stats.armorPenetration, stats.stagger,
            (float) stats.attackDamage, family.getKnockback(), player.world.rand);

        if (result.applied && result.finalDamage > 0.0F) {
            target.setMotion(target.getMotion().add(
                look.x * (0.10D + 0.18D * charge) * stats.weight,
                0.05D + 0.04D * charge,
                look.z * (0.10D + 0.18D * charge) * stats.weight));
            target.velocityChanged = true;
        }
        applyStrikeModifiers(player.getHeldItemMainhand(), player);
    }

    /**
     * Rune Engraver output: {@code ember} ignites, {@code frost} slows, {@code storm}
     * sharpens. A better engraving (higher {@code MexRuneQuality}) lasts longer.
     */
    private float applyRuneEffects(ItemStack stack, LivingEntity target, float damage) {
        if (stack == null || !stack.hasTag()) {
            return damage;
        }
        CompoundNBT tag = stack.getTag();
        if (!tag.contains("MexRune")) {
            return damage;
        }
        int quality = Math.max(1, Math.min(100, tag.getInt("MexRuneQuality")));
        String rune = tag.getString("MexRune");
        switch (rune) {
            case "ember":
                target.setFire(2 + quality / 34);
                break;
            case "frost":
                target.addPotionEffect(new net.minecraft.potion.EffectInstance(
                    net.minecraft.potion.Effects.SLOWNESS, 40 + quality / 2, 1));
                break;
            case "storm":
                damage *= 1.0F + 0.05F + 0.15F * (quality / 100.0F);
                break;
            default:
                break;
        }
        return damage;
    }

    private float applyMomentumBonus(PlayerEntity player, LivingEntity target) {
        if (!player.isSprinting()) {
            return 0.0F;
        }
        Vector3d motion = player.getMotion();
        double speed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        return (float) (MathHelper.clamp(speed, 0.0D, 0.42D) * 11.0D);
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
        return true; // Damage and durability are handled by performStrike.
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
    /** One resolved damage roll, shared by entity hits and dummy strikes. */
    static final class DamageRoll {
        final float damage;
        final boolean crit;

        DamageRoll(float damage, boolean crit) {
            this.damage = damage;
            this.crit = crit;
        }
    }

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
