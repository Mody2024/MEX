package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.entity.VaultlingEntity;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Vaultling renderer with a custom low-poly model built in code.
 *
 * <p>The body is a core cube plus four storage pods, two hover vanes, and an antenna.
 * Animation: pods bob in a sine wave and the whole body tilts toward its motion, so it
 * reads as a floating machine without any texture-atlas model JSON.</p>
 */
public class VaultlingRenderer extends MobRenderer<VaultlingEntity, VaultlingRenderer.VaultlingModel> {
    private static final ResourceLocation TEXTURE =
        new ResourceLocation("mex", "textures/entity/vaultling.png");

    public VaultlingRenderer(EntityRendererManager manager) {
        super(manager, new VaultlingModel(), 0.4F);
    }

    @Override
    public ResourceLocation getEntityTexture(VaultlingEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void preRenderCallback(VaultlingEntity entity, MatrixStack matrices, float partialTick) {
        float bob = MathHelper.sin((entity.ticksExisted + partialTick) * 0.15F) * 0.05F;
        matrices.translate(0.0D, bob, 0.0D);
        float scale = 1.0F + entity.getPodLevel() * 0.08F;
        matrices.scale(scale, scale, scale);
    }

    /** Hand-built model: no external model JSON required. */
    public static class VaultlingModel extends EntityModel<VaultlingEntity> {
        private final ModelRenderer core;
        private final ModelRenderer[] pods = new ModelRenderer[4];
        private final ModelRenderer antenna;
        private final ModelRenderer leftVane;
        private final ModelRenderer rightVane;

        public VaultlingModel() {
            core = new ModelRenderer(this, 0, 0);
            core.addBox(-4.0F, -4.0F, -4.0F, 8, 8, 8);
            core.setRotationPoint(0.0F, 12.0F, 0.0F);
            for (int i = 0; i < 4; i++) {
                ModelRenderer pod = new ModelRenderer(this, 32, 0);
                pod.addBox(-2.5F, -2.0F, -2.5F, 5, 4, 5);
                float angle = (float) (Math.PI / 2.0D * i);
                pod.setRotationPoint(MathHelper.cos(angle) * 7.0F, 13.0F,
                    MathHelper.sin(angle) * 7.0F);
                pods[i] = pod;
            }
            leftVane = new ModelRenderer(this, 0, 16);
            leftVane.addBox(-1.0F, -1.0F, -3.0F, 2, 2, 6);
            leftVane.setRotationPoint(-6.0F, 9.0F, 0.0F);
            rightVane = new ModelRenderer(this, 0, 16);
            rightVane.mirror = true;
            rightVane.addBox(-1.0F, -1.0F, -3.0F, 2, 2, 6);
            rightVane.setRotationPoint(6.0F, 9.0F, 0.0F);
            antenna = new ModelRenderer(this, 48, 0);
            antenna.addBox(-0.5F, -5.0F, -0.5F, 1, 5, 1);
            antenna.setRotationPoint(0.0F, 8.0F, 0.0F);
        }

        @Override
        public void setRotationAngles(VaultlingEntity entity, float limbSwing, float limbSwingAmount,
                                      float ageInTicks, float netHeadYaw, float headPitch) {
            core.rotateAngleY = netHeadYaw * 0.017453292F;
            core.rotateAngleX = headPitch * 0.017453292F;
            antenna.rotateAngleZ = MathHelper.sin(ageInTicks * 0.1F) * 0.3F;
            for (int i = 0; i < pods.length; i++) {
                pods[i].rotateAngleY = ageInTicks * 0.05F + i;
                float angle = (float) (Math.PI / 2.0D * i);
                float radius = 7.0F + MathHelper.sin(ageInTicks * 0.2F + i) * 0.5F;
                pods[i].rotationPointX = MathHelper.cos(angle) * radius;
                pods[i].rotationPointZ = MathHelper.sin(angle) * radius;
            }
            leftVane.rotateAngleZ = MathHelper.sin(ageInTicks * 0.4F) * 0.5F;
            rightVane.rotateAngleZ = -MathHelper.sin(ageInTicks * 0.4F) * 0.5F;
        }

        @Override
        public void render(MatrixStack matrices, com.mojang.blaze3d.vertex.IVertexBuilder buffer,
                           int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
            core.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            for (ModelRenderer pod : pods) {
                pod.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }
            leftVane.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            rightVane.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            antenna.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        }
    }

}
