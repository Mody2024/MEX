package dev.almuddaththir.mex.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.item.UseAction;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * The Traverse Rig: grappling, swinging and zipline traversal.
 *
 * <p>Behaviour (all resolved on the logical server; the client only draws the line):</p>
 * <ul>
 *   <li>Right click a block, or right click holding nothing with a surface in reach, anchors
 *       the cable to that block.</li>
 *   <li>Right click while anchored starts reeling; reeling in the air converts the pull into a
 *       swing arc instead of straight-line flight.</li>
 *   <li>Right click a <em>second</em> block while anchored runs the cable to it too; with two
 *       anchors, reeling rides the line like a zipline.</li>
 *   <li>Sneak + right click releases; so does a broken line of sight, being out of range, or
 *       landing (after the swing has settled).</li>
 *   <li>Sneak while riding brakes instead of accelerating.</li>
 * </ul>
 *
 * <p>Every speed is capped, so there is no infinite flight and no way to teleport through a
 * wall with the cable.</p>
 */
public class TraverseRigItem extends Item {
    private static final String TAG_ANCHOR = "MexAnchor";
    private static final String TAG_ANCHOR_B = "MexAnchorB";
    private static final String TAG_REEL = "MexReelTicks";
    private static final String TAG_USE = "MexUseTicks";
    private static final String TAG_RANGE = "MexRangeUpgrade";
    private static final String TAG_CABLE = "MexCableUpgrade";

    private static final double BASE_RANGE = 26.0D;
    private static final double RANGE_PER_UPGRADE = 10.0D;
    private static final int MAX_UPGRADES = 3;
    /** Hard cap on player speed while attached; the pull can never exceed it. */
    private static final double MAX_SPEED = 1.35D;
    private static final int REEL_TICKS = 12;
    private static final int DURABILITY_PER_SECOND = 1;
    private static final int TICKS_PER_DURABILITY = 40;

    public TraverseRigItem(Properties properties) {
        super(properties);
    }

    // ---------------------------------------------------------------- upgrades

    public static int getRangeUpgrade(ItemStack stack) {
        return stack.getOrCreateTag().getInt(TAG_RANGE);
    }

    public static int getCableUpgrade(ItemStack stack) {
        return stack.getOrCreateTag().getInt(TAG_CABLE);
    }

    /**
     * Applies one upgrade of the given kind (capped at {@link #MAX_UPGRADES}). The caller
     * consumes the upgrade item, so a full rig never eats one for nothing.
     *
     * @return true if the upgrade was applied
     */
    public static boolean applyUpgrade(ItemStack stack, boolean range) {
        String tag = range ? TAG_RANGE : TAG_CABLE;
        int current = stack.getOrCreateTag().getInt(tag);
        if (current >= MAX_UPGRADES) {
            return false;
        }
        stack.getOrCreateTag().putInt(tag, current + 1);
        return true;
    }

    public static double range(ItemStack stack) {
        return BASE_RANGE + RANGE_PER_UPGRADE * getRangeUpgrade(stack);
    }

    // ------------------------------------------------------------------ anchoring

    @Override
    public ActionResultType onItemUse(ItemUseContext context) {
        World world = context.getWorld();
        PlayerEntity player = context.getPlayer();
        if (player == null) {
            return ActionResultType.PASS;
        }
        if (world.isRemote) {
            return ActionResultType.SUCCESS;
        }
        BlockPos pos = context.getPos();
        if (!world.getBlockState(pos).isSolid()) {
            return ActionResultType.PASS;
        }
        if (player.isSneaking()) {
            release(player.getHeldItem(context.getHand()));
            world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_BREAK,
                SoundCategory.PLAYERS, 0.7F, 1.0F);
            return ActionResultType.SUCCESS;
        }
        attach(player.getHeldItem(context.getHand()), pos, world, player);
        return ActionResultType.SUCCESS;
    }

    private void attach(ItemStack stack, BlockPos pos, World world, PlayerEntity player) {
        CompoundNBT tag = stack.getOrCreateTag();
        CompoundNBT anchor = new CompoundNBT();
        anchor.putInt("x", pos.getX());
        anchor.putInt("y", pos.getY());
        anchor.putInt("z", pos.getZ());
        if (!tag.contains(TAG_ANCHOR) || player.isSneaking()) {
            tag.put(TAG_ANCHOR, anchor);
        } else {
            // A second anchor turns the cable into a line: reeling then rides it.
            tag.put(TAG_ANCHOR_B, anchor);
        }
        tag.putInt(TAG_REEL, 0);
        world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_PLACE,
            SoundCategory.PLAYERS, 0.8F, 1.2F);
    }

    private static void release(ItemStack stack) {
        CompoundNBT tag = stack.getOrCreateTag();
        tag.remove(TAG_ANCHOR);
        tag.remove(TAG_ANCHOR_B);
        tag.putInt(TAG_REEL, 0);
        tag.putInt(TAG_USE, 0);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            return ActionResult.resultConsume(stack);
        }
        CompoundNBT tag = stack.getOrCreateTag();
        if (player.isSneaking()) {
            if (tag.contains(TAG_ANCHOR)) {
                release(stack);
                world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_BREAK,
                    SoundCategory.PLAYERS, 0.7F, 1.0F);
            }
            return ActionResult.resultConsume(stack);
        }
        if (!tag.contains(TAG_ANCHOR)) {
            // Nothing anchored yet: an upgrade in the other hand is installed first, then a
            // surface in reach is bitten into.
            if (tryInstallUpgrade(world, player, stack, hand)) {
                return ActionResult.resultConsume(stack);
            }
            tryAttachRaycast(world, player, stack);
            return ActionResult.resultConsume(stack);
        }
        tag.putInt(TAG_REEL, REEL_TICKS);
        // The "rigging up" quest counts real grapple uses; nothing else reported this
        // objective, so the quest could never progress past its crafting step.
        dev.almuddaththir.mex.quest.QuestManager.progress(player,
            dev.almuddaththir.mex.quest.Quest.ObjectiveType.CUSTOM, "grapple_use", 1);
        return ActionResult.resultConsume(stack);
    }

    /**
     * Installs a range or cable upgrade held in the other hand. Returns false (and consumes
     * nothing) when there is no upgrade, or when that upgrade is already maxed.
     */
    private boolean tryInstallUpgrade(World world, PlayerEntity player, ItemStack stack, Hand hand) {
        Hand other = hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
        ItemStack held = player.getHeldItem(other);
        if (held.isEmpty()) {
            return false;
        }
        boolean range;
        if (held.getItem() == dev.almuddaththir.mex.registry.MexItems.RIG_RANGE_UPGRADE.get()) {
            range = true;
        } else if (held.getItem() == dev.almuddaththir.mex.registry.MexItems.RIG_CABLE_UPGRADE.get()) {
            range = false;
        } else {
            return false;
        }
        if (!applyUpgrade(stack, range)) {
            player.sendStatusMessage(new TranslationTextComponent(
                "message.mex.traverse_rig.upgrade_maxed"), true);
            return true;
        }
        if (!player.abilities.isCreativeMode) {
            held.shrink(1);
        }
        world.playSound(null, player.getPosition(), SoundEvents.BLOCK_ANVIL_USE,
            SoundCategory.PLAYERS, 0.7F, 1.6F);
        player.sendStatusMessage(new TranslationTextComponent(range
            ? "message.mex.traverse_rig.range_installed"
            : "message.mex.traverse_rig.cable_installed"), true);
        return true;
    }

    private void tryAttachRaycast(World world, PlayerEntity player, ItemStack stack) {
        Vector3d eye = player.getPositionVec().add(0.0D, player.getEyeHeight(), 0.0D);
        Vector3d end = eye.add(player.getLookVec().scale(range(stack)));
        RayTraceResult hit = world.rayTraceBlocks(new RayTraceContext(eye, end,
            RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
        if (hit.getType() == RayTraceResult.Type.BLOCK) {
            BlockPos pos = ((BlockRayTraceResult) hit).getPos();
            attach(stack, pos, world, player);
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_FISHING_BOBBER_THROW,
                SoundCategory.PLAYERS, 0.8F, 1.4F);
        }
    }

    // ------------------------------------------------------------------- movement

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (world.isRemote || !(entity instanceof PlayerEntity)) {
            return;
        }
        CompoundNBT tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_ANCHOR)) {
            return;
        }
        PlayerEntity player = (PlayerEntity) entity;
        double maxRange = range(stack);
        Vector3d anchorA = readAnchor(tag, TAG_ANCHOR);
        if (anchorA == null) {
            release(stack);
            return;
        }
        Vector3d target = anchorA;
        if (tag.contains(TAG_ANCHOR_B)) {
            // Zipline: ride to the nearer anchor, or hold position between the two.
            Vector3d b = readAnchor(tag, TAG_ANCHOR_B);
            if (b != null) {
                target = player.getPositionVec().distanceTo(anchorA)
                    <= player.getPositionVec().distanceTo(b) ? anchorA : b;
            }
        }
        Vector3d pull = target.subtract(player.getPositionVec().add(0.0D, 1.0D, 0.0D));
        double distance = pull.length();
        if (distance > maxRange || !stillVisible(world, player, target)) {
            release(stack);
            return;
        }

        int reel = tag.getInt(TAG_REEL);
        if (reel <= 0) {
            // Idle line: slack, no free movement. Detach once the player is close enough.
            if (distance < 2.6D) {
                tag.remove(TAG_ANCHOR);
                tag.remove(TAG_ANCHOR_B);
            }
            return;
        }

        tag.putInt(TAG_REEL, reel - 1);
        Vector3d direction = pull.scale(1.0D / Math.max(0.001D, distance));
        Vector3d motion = player.getMotion();
        boolean braking = player.isSneaking();
        double pullStrength = braking ? 0.03D : 0.16D + 0.04D * Math.min(6, reel);
        double nx = motion.x + direction.x * pullStrength;
        double ny = motion.y + direction.y * pullStrength * 0.85D;
        double nz = motion.z + direction.z * pullStrength;
        if (!braking) {
            // The swing: converting a downward pull into forward momentum is what makes the rig
            // an arc rather than a winch. It only ever adds horizontal speed, never height.
            ny += 0.04D;
        } else {
            // Braking bleeds speed toward zero instead of adding more.
            nx *= 0.6D;
            ny *= 0.6D;
            nz *= 0.6D;
        }
        double speed = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (speed > MAX_SPEED) {
            double scale = MAX_SPEED / speed;
            nx *= scale;
            ny *= scale;
            nz *= scale;
        }
        player.setMotion(nx, ny, nz);
        player.velocityChanged = true;
        player.fallDistance = 0.0F;

        // Durability is consumed per second of attached travel, not per tick.
        int used = tag.getInt(TAG_USE) + 1;
        tag.putInt(TAG_USE, used);
        if (used >= TICKS_PER_DURABILITY) {
            tag.putInt(TAG_USE, 0);
            stack.damageItem(DURABILITY_PER_SECOND, player, p -> p.sendBreakAnimation(Hand.MAIN_HAND));
            if (stack.isEmpty()) {
                // The rig broke mid-swing: drop the line rather than leaving it attached.
                return;
            }
        }
        if (player.isOnGround() && reel < 4) {
            tag.remove(TAG_ANCHOR);
            tag.remove(TAG_ANCHOR_B);
            tag.putInt(TAG_REEL, 0);
        }
    }

    @Nullable
    private static Vector3d readAnchor(CompoundNBT tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        CompoundNBT anchor = tag.getCompound(key);
        return new Vector3d(anchor.getInt("x") + 0.5D, anchor.getInt("y") + 0.5D,
            anchor.getInt("z") + 0.5D);
    }

    private boolean stillVisible(World world, PlayerEntity player, Vector3d target) {
        Vector3d eye = player.getPositionVec().add(0.0D, player.getEyeHeight(), 0.0D);
        RayTraceResult hit = world.rayTraceBlocks(new RayTraceContext(eye, target,
            RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
        if (hit.getType() != RayTraceResult.Type.BLOCK) {
            return true;
        }
        BlockPos hitPos = ((BlockRayTraceResult) hit).getPos();
        Vector3d hitVec = new Vector3d(hitPos.getX() + 0.5D, hitPos.getY() + 0.5D,
            hitPos.getZ() + 0.5D);
        return hitVec.distanceTo(target) <= 2.0D;
    }

    /**
     * The anchor the client should draw a line to, or null. Returns the far anchor when a
     * second one is set, so the renderer can draw both ends of the line.
     */
    @Nullable
    public static BlockPos getAnchor(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_ANCHOR)) {
            return null;
        }
        return readBlockPos(tag.getCompound(TAG_ANCHOR));
    }

    /** The second anchor of a zipline, or null when the rig has a single line. */
    @Nullable
    public static BlockPos getSecondAnchor(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_ANCHOR_B)) {
            return null;
        }
        return readBlockPos(tag.getCompound(TAG_ANCHOR_B));
    }

    private static BlockPos readBlockPos(CompoundNBT anchor) {
        return new BlockPos(anchor.getInt("x"), anchor.getInt("y"), anchor.getInt("z"));
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.NONE;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<ITextComponent> tooltip,
                               ITooltipFlag flag) {
        tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig")
            .mergeStyle(TextFormatting.GRAY));
        int rangeUp = getRangeUpgrade(stack);
        int cableUp = getCableUpgrade(stack);
        tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_range",
            (int) range(stack), rangeUp, MAX_UPGRADES).mergeStyle(TextFormatting.AQUA));
        tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_cable",
            cableUp, MAX_UPGRADES).mergeStyle(TextFormatting.AQUA));
        BlockPos anchor = getAnchor(stack);
        if (anchor != null) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_anchored",
                anchor.getX(), anchor.getY(), anchor.getZ()).mergeStyle(TextFormatting.AQUA));
        }
        BlockPos second = getSecondAnchor(stack);
        if (second != null) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_zipline",
                second.getX(), second.getY(), second.getZ()).mergeStyle(TextFormatting.LIGHT_PURPLE));
        }
        super.addInformation(stack, world, tooltip, flag);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged;
    }
}
