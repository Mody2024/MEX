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
 * The Traverse Rig: a grappling and traversal tool.
 *
 * <p>Behaviour:</p>
 * <ul>
 *   <li>Sneak + right click on a block anchors the cable to that block face.</li>
 *   <li>Right click while anchored reels the player toward the anchor with a hard speed cap.</li>
 *   <li>Reeling in the air converts downward momentum into a swing arc (no infinite flight).</li>
 *   <li>Sneak + right click in the air releases the anchor.</li>
 *   <li>Auto-detaches when line-of-sight breaks or the range is exceeded.</li>
 * </ul>
 *
 * <p>All movement is resolved on the logical server; the client only renders the tether.</p>
 */
public class TraverseRigItem extends Item {
    private static final String TAG_ANCHOR = "MexAnchor";
    private static final String TAG_TICKS = "MexReelTicks";
    private static final double MAX_RANGE = 26.0D;
    private static final double MAX_SPEED = 1.35D;

    public TraverseRigItem(Properties properties) {
        super(properties);
    }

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
        CompoundNBT anchor = new CompoundNBT();
        anchor.putInt("x", pos.getX());
        anchor.putInt("y", pos.getY());
        anchor.putInt("z", pos.getZ());
        stack.getOrCreateTag().put(TAG_ANCHOR, anchor);
        stack.getOrCreateTag().putInt(TAG_TICKS, 0);
        world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_PLACE,
            SoundCategory.PLAYERS, 0.8F, 1.2F);
        return ActionResultType.SUCCESS;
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
                tag.remove(TAG_ANCHOR);
                world.playSound(null, player.getPosition(), SoundEvents.BLOCK_CHAIN_BREAK,
                    SoundCategory.PLAYERS, 0.7F, 1.0F);
            }
            return ActionResult.resultConsume(stack);
        }
        if (!tag.contains(TAG_ANCHOR)) {
            // No anchor: fire a short raycast to look for a surface to bite into.
            tryAttachRaycast(world, player, stack);
            return ActionResult.resultConsume(stack);
        }
        tag.putInt(TAG_TICKS, 12);
        return ActionResult.resultConsume(stack);
    }

    private void tryAttachRaycast(World world, PlayerEntity player, ItemStack stack) {
        Vector3d eye = player.getPositionVec().add(0.0D, player.getEyeHeight(), 0.0D);
        Vector3d end = eye.add(player.getLookVec().scale(MAX_RANGE));
        RayTraceResult hit = world.rayTraceBlocks(new RayTraceContext(eye, end,
            RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
        if (hit.getType() == RayTraceResult.Type.BLOCK) {
            BlockRayTraceResult blockHit = (BlockRayTraceResult) hit;
            CompoundNBT anchor = new CompoundNBT();
            anchor.putInt("x", blockHit.getPos().getX());
            anchor.putInt("y", blockHit.getPos().getY());
            anchor.putInt("z", blockHit.getPos().getZ());
            stack.getOrCreateTag().put(TAG_ANCHOR, anchor);
            stack.getOrCreateTag().putInt(TAG_TICKS, 12);
            world.playSound(null, player.getPosition(), SoundEvents.ENTITY_FISHING_BOBBER_THROW,
                SoundCategory.PLAYERS, 0.8F, 1.4F);
        }
    }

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
        CompoundNBT anchor = tag.getCompound(TAG_ANCHOR);
        Vector3d target = new Vector3d(anchor.getInt("x") + 0.5D, anchor.getInt("y") + 0.5D,
            anchor.getInt("z") + 0.5D);
        Vector3d pull = target.subtract(player.getPositionVec().add(0.0D, 1.0D, 0.0D));
        double distance = pull.length();
        if (distance > MAX_RANGE || !stillVisible(world, player, target)) {
            tag.remove(TAG_ANCHOR);
            return;
        }

        int ticks = tag.getInt(TAG_TICKS);
        if (ticks > 0) {
            tag.putInt(TAG_TICKS, ticks - 1);
            Vector3d direction = pull.scale(1.0D / Math.max(0.001D, distance));
            Vector3d current = player.getMotion();
            double reel = 0.16D + 0.04D * Math.min(6, ticks);
            double nx = current.x + direction.x * reel;
            double ny = current.y + direction.y * reel * 0.85D + 0.04D;
            double nz = current.z + direction.z * reel;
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
            tag.putInt("MexUseTicks", tag.getInt("MexUseTicks") + 1);
            if (tag.getInt("MexUseTicks") >= 40) {
                tag.putInt("MexUseTicks", 0);
                stack.damageItem(1, player, p -> p.sendBreakAnimation(Hand.MAIN_HAND));
            }
            if (player.isOnGround() && ticks < 4) {
                tag.remove(TAG_ANCHOR);
            }
        } else if (distance < 2.6D) {
            tag.remove(TAG_ANCHOR);
        }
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

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.NONE;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<ITextComponent> tooltip, ITooltipFlag flag) {
        tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig").mergeStyle(TextFormatting.GRAY));
        BlockPos anchor = getAnchor(stack);
        if (anchor != null) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.traverse_rig_anchored",
                anchor.getX(), anchor.getY(), anchor.getZ()).mergeStyle(TextFormatting.AQUA));
        }
        super.addInformation(stack, world, tooltip, flag);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged;
    }
}
