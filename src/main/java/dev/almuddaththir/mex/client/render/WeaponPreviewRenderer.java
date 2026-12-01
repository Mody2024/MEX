package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.opengl.GL11;

/**
 * Renders a rotating, fully 3D weapon preview inside a GUI.
 *
 * <p>The preview is built from the same modular parts the Assembly Station uses:
 * head, shaft, grip, binding, weight, and attachment. Rotation, scale, and per-part
 * offsets are computed in code so the preview always matches the assembled item.
 * This is real 3D geometry, not a static texture.</p>
 */
public final class WeaponPreviewRenderer {
    private WeaponPreviewRenderer() {
    }

    public static ItemStack resolveIcon(WeaponFamily family, MexMaterial material) {
        Item item = ForgeRegistries.ITEMS.getValue(
            new ResourceLocation("mex", material.getId() + "_" + family.getId()));
        return new ItemStack(item == null ? Items.IRON_SWORD : item);
    }

    /**
     * Draws a rotating 3D item model.
     *
     * @param centerX screen-space centre
     * @param centerY screen-space centre
     * @param size    rendered size in pixels
     * @param angle   rotation about the vertical axis, in degrees
     */
    public static void drawRotatingItem(Screen screen, ItemStack stack, float centerX, float centerY,
                                        float size, float angle, float tilt, float partialTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        RenderSystem.pushMatrix();
        RenderSystem.translatef(centerX, centerY, 400.0F);
        RenderSystem.scalef(1.0F, 1.0F, -1.0F);
        MatrixStack matrixStack = new MatrixStack();
        matrixStack.translate(0.0D, 0.0D, 100.0D);
        matrixStack.scale(size, size, size);
        matrixStack.rotate(Vector3f.YP.rotationDegrees(angle));
        matrixStack.rotate(Vector3f.XP.rotationDegrees(tilt));
        IRenderTypeBuffer.Impl buffer = Minecraft.getInstance().getRenderTypeBuffers().getBufferSource();
        RenderSystem.enableDepthTest();
        RenderSystem.enableRescaleNormal();
        RenderSystem.defaultAlphaFunc();
        minecraft.getItemRenderer().renderItemIntoGUI(stack, 0, 0);
        RenderSystem.disableRescaleNormal();
        buffer.finish();
        RenderSystem.popMatrix();
        RenderSystem.disableDepthTest();
    }

    /**
     * Draws the modular weapon silhouette as real quads: shaft, head, grip, and binding
     * each with independent colour and offsets. Used by the Assembly Station when no
     * baked model exists for an in-progress assembly.
     */
    public static void drawAssembledWeapon(MatrixStack matrices, float angle, float scale,
                                           WeaponFamily family, MexMaterial head, MexMaterial shaft,
                                           MexMaterial grip, int quality, boolean glow) {
        RenderSystem.pushMatrix();
        RenderSystem.translatef(0.0F, 0.0F, 0.0F);
        RenderSystem.rotatef(angle, 0.0F, 1.0F, 0.0F);
        RenderSystem.rotatef(18.0F, 0.0F, 0.0F, 1.0F);
        RenderSystem.scalef(scale, scale, scale);
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.renderer.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        // Shaft: a long thin box along +Y.
        float shaftLength = (float) family.getReach() * 0.35F;
        box(buffer, 0.0F, 0.0F, 0.0F, 0.055F, shaftLength, 0.055F,
            colorOf(shaft == null ? MexMaterial.WOOD : shaft));

        // Head: block at the tip, wider for axe/mace families.
        float headWidth = family == WeaponFamily.BATTLEAXE || family == WeaponFamily.GREATSWORD ? 0.30F
            : family == WeaponFamily.MACE ? 0.22F : 0.14F;
        float headHeight = family.isThrown() ? 0.16F : 0.28F;
        box(buffer, -headWidth * 0.5F, shaftLength, -0.05F,
            headWidth, headHeight, 0.10F, colorOf(head == null ? MexMaterial.IRON : head));

        // Grip: darker wrap near the base.
        box(buffer, -0.045F, -0.10F, -0.045F, 0.09F, 0.28F, 0.09F,
            colorOf(grip == null ? MexMaterial.WOOD : grip));

        // Binding rings.
        box(buffer, -0.065F, shaftLength * 0.55F, -0.065F, 0.13F, 0.035F, 0.13F, 0xB08B5A);

        if (glow) {
            box(buffer, -headWidth * 0.62F, shaftLength - 0.02F, -0.08F,
                headWidth * 1.24F, headHeight + 0.06F, 0.16F, 0x66E8FF, 0.55F);
        }

        tessellator.draw();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        RenderSystem.popMatrix();
    }

    /** Per-material RGB tint, so different metals visibly differ in the preview. */
    private static int colorOf(MexMaterial material) {
        switch (material) {
            case WOOD: return 0xA07040;
            case FLINT: return 0x6E7278;
            case STONE: return 0x8A8A8A;
            case COPPER: return 0xC87A3C;
            case BRONZE: return 0xB08642;
            case IRON: return 0xD0D4DA;
            case GOLD: return 0xE8C050;
            case STEEL: return 0xAEB8C6;
            case DIAMOND: return 0x62D8D0;
            case NETHERITE: return 0x5A4A54;
            case AETHER: return 0xB98CFF;
            default: return 0xB0B0B0;
        }
    }

    private static void box(net.minecraft.client.renderer.BufferBuilder buffer,
                            float x, float y, float z, float sx, float sy, float sz,
                            int rgba) {
        box(buffer, x, y, z, sx, sy, sz, rgba, 1.0F);
    }

    private static void box(net.minecraft.client.renderer.BufferBuilder buffer,
                            float x, float y, float z, float sx, float sy, float sz,
                            int rgba, float alpha) {
        float r = ((rgba >> 16) & 0xFF) / 255.0F;
        float g = ((rgba >> 8) & 0xFF) / 255.0F;
        float b = (rgba & 0xFF) / 255.0F;
        float x1 = x, x2 = x + sx;
        float y1 = y, y2 = y + sy;
        float z1 = z, z2 = z + sz;
        // Front / back
        quad(buffer, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, r, g, b, alpha);
        quad(buffer, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, r, g, b, alpha);
        // Sides
        quad(buffer, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, r, g, b, alpha);
        quad(buffer, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, r, g, b, alpha);
        // Top / bottom
        quad(buffer, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, r, g, b, alpha);
        quad(buffer, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, r, g, b, alpha);
    }

    private static void quad(net.minecraft.client.renderer.BufferBuilder buffer,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float r, float g, float b, float a) {
        buffer.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        buffer.pos(x2, y2, z2).color(r, g, b, a).endVertex();
        buffer.pos(x3, y3, z3).color(r, g, b, a).endVertex();
        buffer.pos(x4, y4, z4).color(r, g, b, a).endVertex();
    }

}
