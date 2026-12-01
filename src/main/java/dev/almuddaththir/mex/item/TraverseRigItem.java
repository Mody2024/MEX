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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * The Traverse Rig: grappling hook, swing line and zipline in one tool.
 *
 * <p>Controls</p>
 * <ul>
 *   <li>Right click a block: fire the cable and bite into that face (primary anchor).</li>
 *   <li>Sneak + right click a block: set a second anchor. Two anchors string a zipline.</li>
 *   <li>Right click in the air with one anchor: reel in. Reeling while falling converts the
 *       fall into a swing arc, and speed is hard-capped so it can never become flight.</li>
 *   <li>Right click in the air with two anchors: ride the zipline to the far anchor.</li>
 *   <li>Sneak + right click in the air: release everything. From cable tier II the safety
 *       brake bleeds off fall speed on release.</li>
 * </ul>
 *
 * <p>The cable tiers up through use (I-IV): each tier lengthens the reach, raises the reel
 * speed cap and, from tier II, unlocks the safety brake. All movement is resolved on the
 * logical server; the client only renders the tether from the synced item NBT.</p>
 */
public class TraverseRigItem extends Item {
    private static final String TAG_ANCHOR = "MexAnchor";
    private static final String TAG_ANCHOR_2 = "MexAnchor2";
    private static final String TAG_TICKS = "MexReelTicks";
    private static final String TAG_ZIPLINE = "MexZipline";
    private static final String TAG_TIER = "MexCableTier";
    private static final String TAG_TIER_XP = "MexCableXp";
    private static final String TAG_USE_TICKS = "MexUseTicks";

    public static final int MAX_CABLE_TIER = 3;
    private static final int XP_PER_TIER = 20;
    private static final int TICKS_PER_XP = 30;

    public TraverseRigItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------ stats

    /** Maximum cable length for a tier (26 blocks at tier I, 50 at tier IV). */
    public static double rangeFor(int tier) {
        return 26.0D + 8.0D * MathHelper.clamp(tier, 0, MAX_CABLE_TIER);
    }

    /** Hard speed cap while reeling, so a grapple can never become flight. */
    public static double speedFor(int tier) {
        return 1.35D + 0.15D * MathHelper.clamp(tier, 0, MAX_CABLE_TIER);
    }

    /** The safety brake needs a reinforced cable. */
    public static boolean hasSafetyBrake(int tier) {
        return tier >= 2;
    }

    public static int cableTier(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        return tag == null ? 0 : MathHelper.clamp(tag.getInt(TAG_TIER), 0, MAX_CABLE_TIER);
    }

    // ------------------------------------------------------------------ interaction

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
        ItemStack stack = context.getItem();
        CompoundNBT tag = stack.getOrCreateTag();
        boolean second = player.isSneaking();
        if (second && !tag.contains(TAG_ANCHOR)) {
            // A second anchor only makes sense once there is a first one.
            second = false;
        }
        tag.put(second ? TAG_ANCHOR_2 : TAG_ANCHOR, anchorTag(pos));
        if (!second) {
            // Re-biting the primary anchor starts a fresh reel.
            tag.remove(TAG_ZIPLINE);
            tag.putInt(TAG_TICKS, 12);
        }
        tag.putInt(TAG_TICKS, 12);
        world.playSound(null, player.getPosition(),
            second ? SoundEvents.BLOCK_CHAIN_PLACE : SoundEvents.ENTITY_FISHING_BOBBER_THROW,
            SoundCategory.PLAYERS, 0.8F, second ? 1.4F : 1.1F);
        player.sendStatusMessage(new TranslationTextComponent(second
            ? "message.mex.rig_anchor_second" : "message.mex.rig_anchor_set"), true);
        return ActionResultType.SUCCESS;
    }

    private static CompoundNBT anchorTag(BlockPos pos) {
        CompoundNBT anchor = new CompoundNBT();
        anchor.putInt("x", pos.getX());
        anchor.putInt("y", pos.getY());
        anchor.putInt("z", pos.getZ());
        return anchor;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            return ActionResult.resultConsume(stack);
        }
        CompoundNBT tag = stack.getOrCreateTag();
        if (player.isSneaking()) {
            boolean hadAnchor = tag.contains(TAG_ANCHOR) || tag.contains(TAG_ANCHOR_2);
            release(world, player, stack);
            if (!hadAnchor) {
                return ActionResult.resultPass(stack);
            }
            return ActionResult.resultConsume(stack);
        }
        boolean zipline = tag.contains(TAG_ANCHOR) && tag.contains(TAG_ANCHOR_2);
        if (!tag.contains(TAG_ANCHOR)) {
            // No anchor yet: fire a short raycast to look for a surface to bite into.
            tryAttachRaycast(world, player, stack);
            return ActionResult.resultConsume(stack);
        }
        if (zipline) {
            tag.putBoolean(TAG_ZIPLINE, true);
            tag.putInt(TAG_TICKS, 200);
            world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_STEP,
                SoundCategory.PLAYERS, 0.7F, 1.0F);
            player.sendStatusMessage(
                new TranslationTextComponent("message.mex.rig_zipline"), true);
            return ActionResult.resultConsume(stack);
        }
        tag.remove(TAG_ZIPLINE);
        tag.putInt(TAG_TICKS, 12);
        return ActionResult.resultConsume(stack);
    }

    private void tryAttachRaycast(World world, PlayerEntity player, ItemStack stack) {
        Vector3d eye = player.getPositionVec().add(0.0D, player.getEyeHeight(), 0.0D);
        Vector3d end = eye.add(player.getLookVec().scale(rangeFor(cableTier(stack))));
        RayTraceResult hit = world.rayTraceBlocks(new RayTraceContext(eye, end,
            RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
        if (hit.getType() == RayTraceResult.Type.BLOCK) {
            BlockRayTraceResult blockHit = (BlockRayTraceResult) hit;
            CompoundNBT tag = stack.getOrCreateTag();
            tag.put(TAG_ANCHOR, anchorTag(blockHit.getPos()));
            tag.putInt(TAG_TICKS, 12);
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_FISHING_BOBBER_THROW,
                SoundCategory.PLAYERS, 0.8F, 1.4F);
        }
    }

    /** Drops the cable; with a reinforced cable it also brakes the fall on the way out. */
    private void release(World world, PlayerEntity player, ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        boolean braked = tag != null && (tag.contains(TAG_ANCHOR) || tag.contains(TAG_ANCHOR_2))
            && hasSafetyBrake(cableTier(stack)) && !player.isOnGround();
        if (tag != null) {
            tag.remove(TAG_ANCHOR);
            tag.remove(TAG_ANCHOR_2);
            tag.remove(TAG_ZIPLINE);
            tag.remove(TAG_TICKS);
        }
        if (braked) {
            Vector3d motion = player.getMotion();
            double y = Math.max(motion.y, -0.32D);
            player.setMotion(motion.x * 0.6D, y, motion.z * 0.6D);
            player.velocityChanged = true;
            player.fallDistance = 0.0F;
            world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_BREAK,
                SoundCategory.PLAYERS, 0.7F, 0.8F);
            player.sendStatusMessage(
                new TranslationTextComponent("message.mex.rig_brake"), true);
        } else {
            world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_BREAK,
                SoundCategory.PLAYERS, 0.7F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (world.isRemote || !(entity instanceof PlayerEntity)) {
            return;
        }
        CompoundNBT tag = stack.getTag();
        if (tag == null) {
            return;
        }
        PlayerEntity player = (PlayerEntity) entity;
        boolean zipline = tag.getBoolean(TAG_ZIPLINE) && tag.contains(TAG_ANCHOR)
            && tag.contains(TAG_ANCHOR_2);
        if (zipline) {
            tickZipline(world, player, stack, tag);
            return;
        }
        if (!tag.contains(TAG_ANCHOR)) {
            return;
        }
        tickReel(world, player, stack, tag);
    }

    private void tickReel(World world, PlayerEntity player, ItemStack stack, CompoundNBT tag) {
        int tier = cableTier(stack);
        Vector3d target = anchorPos(tag.getCompound(TAG_ANCHOR));
        Vector3d pull = target.subtract(player.getPositionVec().add(0.0D, 1.0D, 0.0D));
        double distance = pull.length();
        if (distance > rangeFor(tier) || !stillVisible(world, player, target)) {
            release(world, player, stack);
            return;
        }
        int ticks = tag.getInt(TAG_TICKS);
        if (ticks <= 0) {
            if (distance < 2.6D) {
                release(world, player, stack);
            }
            return;
        }
        tag.putInt(TAG_TICKS, ticks - 1);
        Vector3d direction = pull.scale(1.0D / Math.max(0.001D, distance));
        Vector3d current = player.getMotion();
        double reel = 0.16D + 0.04D * Math.min(6, ticks);
        double nx = current.x + direction.x * reel;
        double ny = current.y + direction.y * reel * 0.85D + 0.04D;
        double nz = current.z + direction.z * reel;
        double max = speedFor(tier);
        double speed = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (speed > max) {
            double scale = max / speed;
            nx *= scale;
            ny *= scale;
            nz *= scale;
        }
        player.setMotion(nx, ny, nz);
        player.velocityChanged = true;
        player.fallDistance = 0.0F;
        wearAndProgress(stack, player, tag);
        if (player.isOnGround() && ticks < 4) {
            release(world, player, stack);
        }
    }

    /** Rides the cable between the two anchors, keeping the player on the line. */
    private void tickZipline(World world, PlayerEntity player, ItemStack stack, CompoundNBT tag) {
        int tier = cableTier(stack);
        Vector3d a = anchorPos(tag.getCompound(TAG_ANCHOR));
        Vector3d b = anchorPos(tag.getCompound(TAG_ANCHOR_2));
        double max = rangeFor(tier);
        if (a.distanceTo(b) > max * 1.5D || !stillVisible(world, player, a) && !stillVisible(world, player, b)) {
            release(world, player, stack);
            return;
        }
        int ticks = tag.getInt(TAG_TICKS);
        if (ticks <= 0) {
            release(world, player, stack);
            return;
        }
        tag.putInt(TAG_TICKS, ticks - 1);
        Vector3d ab = b.subtract(a);
        double lengthSq = ab.lengthSquared();
        if (lengthSq < 1.0E-4D) {
            release(world, player, stack);
            return;
        }
        Vector3d position = player.getPositionVec();
        double t = MathHelper.clamp(position.subtract(a).dotProduct(ab) / lengthSq, 0.0D, 1.0D);
        Vector3d onCable = a.add(ab.scale(t));
        // Off-cable distance decides whether the player is still riding or has fallen off.
        if (position.distanceTo(onCable) > 4.0D) {
            release(world, player, stack);
            return;
        }
        if (t >= 0.995D) {
            release(world, player, stack);
            player.sendStatusMessage(new TranslationTextComponent("message.mex.rig_arrived"), true);
            return;
        }
        Vector3d direction = ab.normalize();
        Vector3d correction = onCable.subtract(position).scale(0.18D);
        double speed = speedFor(tier) * 1.25D;
        double nx = direction.x * speed + correction.x;
        double ny = direction.y * speed + correction.y;
        double nz = direction.z * speed + correction.z;
        double magnitude = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (magnitude > speed) {
            double scale = speed / magnitude;
            nx *= scale;
            ny *= scale;
            nz *= scale;
        }
        player.setMotion(nx, ny, nz);
        player.velocityChanged = true;
        player.fallDistance = 0.0F;
        wearAndProgress(stack, player, tag);
    }

    /** Durability wear plus cable reinforcement progress. */
    private void wearAndProgress(ItemStack stack, PlayerEntity player, CompoundNBT tag) {
        int useTicks = tag.getInt(TAG_USE_TICKS) + 1;
        if (useTicks >= 40) {
            tag.putInt(TAG_USE_TICKS, 0);
            stack.damageItem(1, player, p -> p.sendBreakAnimation(Hand.MAIN_HAND));
        } else {
            tag.putInt(TAG_USE_TICKS, useTicks);
        }
        int tier = cableTier(stack);
        if (tier >= MAX_CABLE_TIER) {
            return;
        }
        int xp = tag.getInt(TAG_TIER_XP) + 1;
        if (xp >= TICKS_PER_XP * 1) {
            // Every 30 riding ticks is one reinforcement point.
            tag.putInt(TAG_TIER_XP, xp - TICKS_PER_XP);
            int points = tag.getInt("MexCablePoints") + 1;
            tag.putInt("MexCablePoints", points);
            if (points >= XP_PER_TIER) {
                tag.putInt("MexCablePoints", 0);
                tag.putInt(TAG_TIER, tier + 1);
                player.sendStatusMessage(new TranslationTextComponent("message.mex.rig_tier_up",
                    new StringTextComponent(roman(tier + 1))), true);
                player.world.playSound(null, player.getPosition(),
                    SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.5F, 1.5F);
            }
        } else {
            tag.putInt(TAG_TIER_XP, xp);
        }
    }

    private static String roman(int tier) {
        switch (tier) {
            case 1: return "I";
            case 2: return "II";
            case 3: return "III";
            case 4: return "IV";
            default: return String.valueOf(tier);
        }
    }

    private static Vector3d anchorPos(CompoundNBT anchor) {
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
        return ((BlockRayTraceResult) hit).getPos()
            .distanceSq(new net.minecraft.util.math.BlockPos(target)) <= 4.0D;
    }

    /** Reads the current anchor for client-side tether rendering. */
    @Nullable
    public static BlockPos getAnchor(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_ANCHOR)) {
            return null;
        }
        CompoundNBT anchor = tag.getCompound(TAG_ANCHOR);
        return new BlockPos(anchor.getInt("x"), anchor.getInt("y"), anchor.getInt("z"));
    }

    /** Reads the second anchor (zipline end) for client-side cable rendering. */
    @Nullable
    public static BlockPos getSecondAnchor(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_ANCHOR_2)) {
            return null;
        }
        CompoundNBT anchor = tag.getCompound(TAG_ANCHOR_2);
        return new BlockPos(anchor.getInt("x"), anchor.getInt("y"), anchor.getInt("z"));
    }

    public static boolean isZiplining(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_ZIPLINE);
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
        int tier = cableTier(stack);
        tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_tier",
            new StringTextComponent(roman(tier + 1)),
            new StringTextComponent(String.valueOf((int) rangeFor(tier))),
            new StringTextComponent(String.format("%.2f", speedFor(tier))))
            .mergeStyle(TextFormatting.AQUA));
        if (!hasSafetyBrake(tier)) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_brake_locked")
                .mergeStyle(TextFormatting.DARK_GRAY));
        }
        BlockPos anchor = getAnchor(stack);
        if (anchor != null) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_anchored",
                anchor.getX(), anchor.getY(), anchor.getZ()).mergeStyle(TextFormatting.AQUA));
        }
        BlockPos second = getSecondAnchor(stack);
        if (second != null) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_zipline_ready",
                second.getX(), second.getY(), second.getZ()).mergeStyle(TextFormatting.GREEN));
        }
        super.addInformation(stack, world, tooltip, flag);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged;
    }
}
