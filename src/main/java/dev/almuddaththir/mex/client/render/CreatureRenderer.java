package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.almuddaththir.mex.entity.MexCreatureEntity;
import dev.almuddaththir.mex.entity.MobArchetype;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Renderer for every MEX creature.
 *
 * <p>Builds a low-poly silhouette from the archetype's {@code bodyShape} and tints it using
 * the archetype's primary/accent colours. Six declared body shapes (humanoid, quad, blob,
 * wraith, brute, maw, manta, tall, beast) cover the roster without a baked model per mob.</p>
 */
public class CreatureRenderer extends MobRenderer<MexCreatureEntity, CreatureRenderer.CreatureModel> {
    private static final ResourceLocation TEX_WHITE =
        new ResourceLocation("mex", "textures/entity/vaultling.png");

    public CreatureRenderer(EntityRendererManager manager) {
        super(manager, new CreatureModel(), 0.5F);
    }

    @Override
    public ResourceLocation getEntityTexture(MexCreatureEntity entity) {
        return TEX_WHITE;
    }

    @Override
    protected void preRenderCallback(MexCreatureEntity entity, MatrixStack matrices, float partialTick) {
        MobArchetype archetype = entity.getArchetype();
        if (archetype == null) {
            return;
        }
        float scale = (float) Math.max(0.6D, archetype.height / 1.9D);
        matrices.scale(scale, scale, scale);
        if (entity.isStaggered()) {
            matrices.translate(0.0D, -0.08D, 0.0D);
            matrices.scale(1.06F, 0.94F, 1.06F);
        }
    }

    /** Vertex-coloured model: shape comes from the archetype, colour from its palette. */
    public static class CreatureModel extends EntityModel<MexCreatureEntity> {
        private final ModelRenderer root;
        private float r = 0.6F;
        private float g = 0.6F;
        private float b = 0.6F;
        private float ar = 0.4F;
        private float ag = 0.4F;
        private float ab = 0.4F;
        private String shape = "humanoid";

        public CreatureModel() {
            this.root = new ModelRenderer(this, 0, 0);
            // A single unit-ish cube; the shape builder positions extra parts in setRotationAngles.
            this.root.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8);
        }

        @Override
        public void setRotationAngles(MexCreatureEntity entity, float limbSwing, float limbSwingAmount,
                                      float ageInTicks, float netHeadYaw, float headPitch) {
            MobArchetype archetype = entity.getArchetype();
            if (archetype != null) {
                shape = archetype.bodyShape;
                int primary = archetype.primaryColor;
                int accent = archetype.accentColor;
                r = ((primary >> 16) & 0xFF) / 255.0F;
                g = ((primary >> 8) & 0xFF) / 255.0F;
                b = (primary & 0xFF) / 255.0F;
                ar = ((accent >> 16) & 0xFF) / 255.0F;
                ag = ((accent >> 8) & 0xFF) / 255.0F;
                ab = (accent & 0xFF) / 255.0F;
            }
            float bob = MathHelper.sin(ageInTicks * 0.12F) * 0.03F;
            if ("wraith".equals(shape) || "tall".equals(shape)) {
                bob = MathHelper.sin(ageInTicks * 0.2F) * 0.08F;
            }
            this.root.rotationPointY = bob;
            this.root.rotateAngleY = netHeadYaw * 0.017453292F;
            this.root.rotateAngleX = headPitch * 0.017453292F * 0.6F;
            this.root.rotateAngleZ = MathHelper.sin(limbSwing * 0.6F) * 0.05F * limbSwingAmount;
        }

        @Override
        public void render(MatrixStack matrices, IVertexBuilder buffer, int packedLight,
                           int packedOverlay, float red, float green, float blue, float alpha) {
            if ("humanoid".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.6D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.55F, 1.1F, 0.35F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.30F, 0.30F, 0.30F, 0.0F, 0.70F, 0.0F);
                matrices.pop();
            } else if ("quad".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.85D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.45F, 0.45F, 0.95F, 0.0F, 0.05F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.32F, 0.32F, 0.32F, 0.0F, 0.12F, -0.62F);
                matrices.pop();
            } else if ("blob".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.85D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.55F, 0.42F, 0.55F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.22F, 0.22F, 0.22F, 0.0F, 0.28F, 0.0F);
                matrices.pop();
            } else if ("wraith".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.4D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.40F, 1.2F, 0.30F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.26F, 0.26F, 0.26F, 0.0F, 0.75F, 0.0F);
                matrices.pop();
            } else if ("brute".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -1.1D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.85F, 1.35F, 0.65F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.42F, 0.38F, 0.42F, 0.0F, 0.86F, 0.0F);
                matrices.pop();
            } else if ("maw".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.6D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 1.05F, 0.62F, 1.15F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.55F, 0.18F, 0.55F, 0.0F, 0.10F, 0.45F);
                matrices.pop();
            } else if ("manta".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.3D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 1.5F, 0.22F, 0.9F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.24F, 0.24F, 0.24F, 0.0F, 0.1F, -0.5F);
                matrices.pop();
            } else if ("beast".equals(shape)) {
                matrices.push();
                matrices.translate(0.0D, -0.8D, 0.0D);
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.62F, 0.60F, 0.85F, 0.0F, 0.0F, 0.0F);
                cube(matrices, buffer, packedLight, packedOverlay, ar, ag, ab, 0.36F, 0.34F, 0.40F, 0.0F, 0.24F, -0.55F);
                matrices.pop();
            } else {
                cube(matrices, buffer, packedLight, packedOverlay, r, g, b, 0.5F, 1.0F, 0.4F, 0.0F, 0.0F, 0.0F);
            }
        }

        /** Draws a coloured box centred at (x,y,z) with the given size. */
        private void cube(MatrixStack matrices, IVertexBuilder buffer, int light, int overlay,
                          float cr, float cg, float cb, float sx, float sy, float sz,
                          float x, float y, float z) {
            matrices.push();
            matrices.translate(x, y, z);
            matrices.scale(sx, sy, sz);
            this.root.render(matrices, buffer, light, overlay, cr, cg, cb, 1.0F);
            matrices.pop();
        }
    }

    @SuppressWarnings("unused")
    private static void types(IRenderTypeBuffer buffer, RenderType type, Entity e) {
    }
}
