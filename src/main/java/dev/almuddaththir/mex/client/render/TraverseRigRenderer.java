package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.almuddaththir.mex.item.TraverseRigItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Draws the Traverse Rig's cable in the world.
 *
 * <p>The usable part of a grapple is knowing where the line is and whether it is still intact.
 * Without this the rig reels the player toward an invisible point. The cable is drawn from the
 * player's hand to each anchor, sagging slightly when slack, using {@link RenderType#getLines()}
 * so it costs one draw call and no texture.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class TraverseRigRenderer {

    private TraverseRigRenderer() {
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) {
            return;
        }
        if (!dev.almuddaththir.mex.MexConfig.CLIENT.weaponTrails.get()) {
            // "Swing trails" covers the rig's cable: it is the same visual budget, and a player
            // turning effects off on a low-end machine wants the lines gone too.
            return;
        }
        ItemStack rig = findRig(player);
        if (rig.isEmpty()) {
            return;
        }
        BlockPos anchor = TraverseRigItem.getAnchor(rig);
        if (anchor == null) {
            return;
        }
        // RenderWorldLast's matrix stack is already camera-relative, so the cable must be too.
        Vector3d view = mc.gameRenderer.getActiveRenderInfo().getProjectedView();
        Vector3d hand = player.getEyePosition(event.getPartialTicks()).subtract(view);
        Vector3d a = new Vector3d(anchor.getX() + 0.5D, anchor.getY() + 0.5D,
            anchor.getZ() + 0.5D).subtract(view);
        MatrixStack matrices = event.getMatrixStack();
        IRenderTypeBuffer.Impl buffers = mc.getRenderTypeBuffers().getBufferSource();
        IVertexBuilder lines = buffers.getBuffer(RenderType.getLines());
        Matrix4f matrix = matrices.getLast().getMatrix();
        drawCable(lines, matrix, hand, a, 0.62F, 0.85F, 1.0F);
        BlockPos second = TraverseRigItem.getSecondAnchor(rig);
        if (second != null) {
            Vector3d b = new Vector3d(second.getX() + 0.5D, second.getY() + 0.5D,
                second.getZ() + 0.5D).subtract(view);
            drawCable(lines, matrix, hand, b, 0.80F, 0.62F, 1.0F);
            // The line itself, so a zipline reads as one cable between two anchors.
            drawSegment(lines, matrix, a, b, 0.35F, 0.55F, 0.75F);
        }
        // Flush the line batch now; the shared buffer source is otherwise drained later in the
        // frame, which would draw one frame behind the player.
        buffers.finish(RenderType.getLines());
    }

    private static ItemStack findRig(ClientPlayerEntity player) {
        for (Hand hand : Hand.values()) {
            ItemStack stack = player.getHeldItem(hand);
            if (stack.getItem() instanceof TraverseRigItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Draws a cable as a few segments with a small sag, so it looks like slack line. */
    private static void drawCable(IVertexBuilder lines, Matrix4f matrix, Vector3d from,
                                  Vector3d to, float red, float green, float blue) {
        int segments = 12;
        double distance = from.distanceTo(to);
        double sag = Math.min(0.8D, 0.06D * distance);
        Vector3d previous = from;
        for (int i = 1; i <= segments; i++) {
            double t = (double) i / segments;
            Vector3d point = from.add(to.subtract(from).scale(t))
                .add(0.0D, -Math.sin(Math.PI * t) * sag, 0.0D);
            drawSegment(lines, matrix, previous, point, red, green, blue);
            previous = point;
        }
    }

    private static void drawSegment(IVertexBuilder lines, Matrix4f matrix, Vector3d from,
                                    Vector3d to, float red, float green, float blue) {
        float ax = (float) from.x, ay = (float) from.y, az = (float) from.z;
        float bx = (float) to.x, by = (float) to.y, bz = (float) to.z;
        lines.pos(matrix, ax, ay, az).color(red, green, blue, 1.0F).endVertex();
        lines.pos(matrix, bx, by, bz).color(red, green, blue, 1.0F).endVertex();
    }
}
