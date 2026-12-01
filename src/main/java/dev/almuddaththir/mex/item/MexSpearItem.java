package dev.almuddaththir.mex.item;

import dev.almuddaththir.mex.registry.MexEnchantments;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.UseAction;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/**
 * MEX's first signature weapon implementation.
 *
 * Left-click retains the normal tiered melee attack. Right-click charges a
 * forward thrust; releasing the use key executes a server-authoritative,
 * line-of-sight checked hit against the closest target in the spear's forward
 * cone. Charge is deliberately short so the weapon remains responsive.
 */
public final class MexSpearItem extends SwordItem {
    private static final int MAX_CHARGE_TICKS = 24;
    private static final int MIN_CHARGE_TICKS = 6;
    private static final double THRUST_REACH = 3.65D;
    private static final double MIN_AIM_DOT = 0.72D;

    public MexSpearItem(MexItemTier tier, int attackDamage, float attackSpeed) {
        super(tier, attackDamage, attackSpeed,
            new Properties().group(ItemGroup.COMBAT).maxStackSize(1));
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.getCooldownTracker().hasCooldown(this)) {
            player.setActiveHand(hand);
            return ActionResult.resultConsume(stack);
        }
        return ActionResult.resultFail(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.SPEAR;
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World world, LivingEntity user, int timeLeft) {
        if (world.isRemote || !(user instanceof PlayerEntity)) {
            return;
        }

        PlayerEntity player = (PlayerEntity) user;
        int chargedTicks = Math.min(MAX_CHARGE_TICKS, getUseDuration(stack) - timeLeft);
        if (chargedTicks < MIN_CHARGE_TICKS || player.getCooldownTracker().hasCooldown(this)) {
            return;
        }

        float charge = (float) (chargedTicks - MIN_CHARGE_TICKS)
            / (float) (MAX_CHARGE_TICKS - MIN_CHARGE_TICKS);
        charge = Math.max(0.0F, Math.min(1.0F, charge));

        LivingEntity target = findThrustTarget(player, world);
        if (target == null) {
            player.getCooldownTracker().setCooldown(this, 7);
            return;
        }

        float thrustDamage = 2.0F + charge * 5.0F;
        boolean hit = target.attackEntityFrom(
            net.minecraft.util.DamageSource.causePlayerDamage(player), thrustDamage);

        if (hit) {
            Vector3d look = player.getLookVec();
            target.setMotion(target.getMotion().add(look.x * (0.18D + charge * 0.32D),
                0.08D + charge * 0.10D, look.z * (0.18D + charge * 0.32D)));
            target.velocityChanged = true;
        }

        player.addExhaustion(0.25F + charge * 0.35F);
        int lungeLevel = EnchantmentHelper.getEnchantmentLevel(MexEnchantments.LUNGE.get(), stack);
        if (lungeLevel > 0) {
            Vector3d current = player.getMotion();
            Vector3d forward = player.getLookVec();
            double propulsion = 0.24D + (0.16D * lungeLevel) + (0.18D * charge);
            double horizontalX = current.x + forward.x * propulsion;
            double horizontalZ = current.z + forward.z * propulsion;
            double horizontalLength = Math.sqrt(horizontalX * horizontalX + horizontalZ * horizontalZ);
            double maxHorizontal = 0.95D + 0.12D * lungeLevel;
            if (horizontalLength > maxHorizontal) {
                horizontalX = horizontalX / horizontalLength * maxHorizontal;
                horizontalZ = horizontalZ / horizontalLength * maxHorizontal;
            }

            // Only add a small hop while grounded; do not create sustained flight.
            double vertical = current.y;
            if (player.isOnGround() && !player.isInWater()) {
                vertical = Math.max(vertical, 0.10D + 0.035D * lungeLevel);
            }
            player.setMotion(horizontalX, vertical, horizontalZ);
            player.velocityChanged = true;
            player.addExhaustion(0.15F * lungeLevel);
        }

        player.getCooldownTracker().setCooldown(this, 14);
        stack.damageItem(1, player, entity -> entity.sendBreakAnimation(player.getActiveHand()));
    }

    private LivingEntity findThrustTarget(PlayerEntity player, World world) {
        Vector3d eye = player.getPositionVec().add(0.0D, player.getEyeHeight(), 0.0D);
        Vector3d look = player.getLookVec();
        AxisAlignedBB searchBox = player.getBoundingBox().grow(THRUST_REACH, 2.0D, THRUST_REACH);

        LivingEntity best = null;
        double bestDistance = THRUST_REACH * THRUST_REACH;
        for (LivingEntity candidate : world.getEntitiesWithinAABB(LivingEntity.class, searchBox,
                entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
            Vector3d center = candidate.getBoundingBox().getCenter();
            Vector3d offset = center.subtract(eye);
            double distanceSquared = offset.lengthSquared();
            if (distanceSquared < 0.0001D || distanceSquared > bestDistance) {
                continue;
            }

            Vector3d direction = offset.normalize();
            if (look.dotProduct(direction) < MIN_AIM_DOT || !player.canEntityBeSeen(candidate)) {
                continue;
            }

            best = candidate;
            bestDistance = distanceSquared;
        }
        return best;
    }
}
