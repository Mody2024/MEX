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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
    // Reuse texture identifiers instead of allocating a ResourceLocation on every render frame.
    private static final Map<String, ResourceLocation> TEXTURES = new ConcurrentHashMap<>();

    public CreatureRenderer(EntityRendererManager manager) {
        super(manager, new CreatureModel(), 0.25F);
    }

    @Override
    public ResourceLocation getEntityTexture(MexCreatureEntity entity) {
        MobArchetype archetype = entity.getArchetype();
        if (archetype == null) {
            return TEX_WHITE;
        }
        return TEXTURES.computeIfAbsent(archetype.id,
            id -> new ResourceLocation("mex", "textures/entity/" + id + ".png"));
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
        private String archetypeId = "";
        private float walkSwing;
        private float walkAmount;
        private boolean detailedModel;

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
                archetypeId = archetype.id;
                int primary = archetype.primaryColor;
                int accent = archetype.accentColor;
                r = ((primary >> 16) & 0xFF) / 255.0F;
                g = ((primary >> 8) & 0xFF) / 255.0F;
                b = (primary & 0xFF) / 255.0F;
                ar = ((accent >> 16) & 0xFF) / 255.0F;
                ag = ((accent >> 8) & 0xFF) / 255.0F;
                ab = (accent & 0xFF) / 255.0F;
            }
            this.walkSwing = limbSwing;
            this.walkAmount = MathHelper.clamp(limbSwingAmount, 0.0F, 1.0F);
            net.minecraft.client.entity.player.ClientPlayerEntity player = net.minecraft.client.Minecraft.getInstance().player;
            // Far-away mobs use a single silhouette; reserve the decorative cuboids for nearby mobs.
            this.detailedModel = player == null || entity.getDistanceSq(player) <= 24.0D * 24.0D
                || dev.almuddaththir.mex.entity.BossArchetypes.isBoss(archetypeId);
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
            // Avoid emitting four extra limb meshes for every visible mob every frame.
            // Bosses are rare, so retain their animated silhouette while regular creatures
            // use the lighter static limb silhouette for better FPS in modpacks.
            if (detailedModel) {
                if (dev.almuddaththir.mex.entity.BossArchetypes.isBoss(archetypeId)) {
                    renderLocomotion(matrices, buffer, packedLight, packedOverlay);
                }
                renderSignature(matrices, buffer, packedLight, packedOverlay);
                renderIndividualSignature(matrices, buffer, packedLight, packedOverlay);
            }
        }

        /** Lightweight procedural gait for the shared low-poly creature model. */
        private void renderLocomotion(MatrixStack matrices, IVertexBuilder buffer, int light, int overlay) {
            float stride = MathHelper.sin(walkSwing * 0.72F) * 0.22F * walkAmount;
            float opposite = -stride;
            if ("humanoid".equals(shape) || "brute".equals(shape) || "tall".equals(shape)) {
                float legWidth = "brute".equals(shape) ? 0.24F : 0.15F;
                cube(matrices, buffer, light, overlay, r, g, b, legWidth, 0.34F, 0.18F, -0.22F, -0.66F + stride, 0.0F);
                cube(matrices, buffer, light, overlay, r, g, b, legWidth, 0.34F, 0.18F, 0.22F, -0.66F + opposite, 0.0F);
                if (!"tall".equals(shape)) {
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.38F, 0.14F, -0.43F, -0.18F + opposite, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.38F, 0.14F, 0.43F, -0.18F + stride, 0.0F);
                }
            } else if ("quad".equals(shape) || "beast".equals(shape)) {
                float leg = "beast".equals(shape) ? 0.20F : 0.15F;
                cube(matrices, buffer, light, overlay, r, g, b, leg, 0.38F, leg, -0.34F, -0.48F + stride, -0.38F);
                cube(matrices, buffer, light, overlay, r, g, b, leg, 0.38F, leg, 0.34F, -0.48F + opposite, -0.38F);
                cube(matrices, buffer, light, overlay, r, g, b, leg, 0.38F, leg, -0.34F, -0.48F + opposite, 0.38F);
                cube(matrices, buffer, light, overlay, r, g, b, leg, 0.38F, leg, 0.34F, -0.48F + stride, 0.38F);
            } else if ("manta".equals(shape)) {
                float fin = MathHelper.sin(walkSwing * 0.45F) * 0.12F * walkAmount;
                cube(matrices, buffer, light, overlay, ar, ag, ab, 0.82F, 0.08F, 0.42F, -0.92F, fin, 0.0F);
                cube(matrices, buffer, light, overlay, ar, ag, ab, 0.82F, 0.08F, 0.42F, 0.92F, -fin, 0.0F);
            } else if ("wraith".equals(shape) || "blob".equals(shape) || "maw".equals(shape)) {
                float pulse = MathHelper.sin(walkSwing * 0.5F) * 0.10F * walkAmount;
                cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.42F, 0.12F, -0.34F, -0.35F + pulse, 0.0F);
                cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.42F, 0.12F, 0.34F, -0.35F - pulse, 0.0F);
            }
        }

        /**
         * Small archetype-specific features distinguish creatures that share a broad
         * locomotion/body family. This keeps the renderer lightweight while avoiding
         * identical silhouettes for every member of a family.
         */
        private void renderIndividualSignature(MatrixStack matrices, IVertexBuilder buffer,
                                               int light, int overlay) {
            switch (archetypeId) {
                case "hollow_soldier":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.42F, 0.10F, 0.52F, 0.0F, 0.34F, 0.0F);
                    break;
                case "crypt_archer":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.08F, 0.82F, 0.08F, -0.58F, 0.05F, 0.0F);
                    break;
                case "grave_knight":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.62F, 0.10F, 0.56F, 0.0F, 0.34F, 0.0F);
                    break;
                case "bone_reaver":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.10F, 0.72F, 0.10F, -0.54F, 0.0F, -0.12F);
                    break;
                case "rift_wraith":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.58F, 0.08F, 0.10F, 0.0F, -0.44F, 0.0F);
                    break;
                case "voidling":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.10F, 0.10F, 0.10F, 0.0F, 0.36F, -0.48F);
                    break;
                case "end_stalker":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.10F, 0.42F, 0.10F, 0.0F, 1.08F, 0.0F);
                    break;
                case "ash_walker":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.56F, 0.14F, 0.0F, 0.78F, -0.28F);
                    break;
                case "ashfiend":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.18F, 0.18F, 0.0F, 0.86F, -0.48F);
                    break;
                case "obsidian_brute":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.82F, 0.18F, 0.82F, 0.0F, 0.98F, 0.0F);
                    break;
                case "iron_husk":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.52F, 0.12F, 0.62F, 0.0F, 0.72F, 0.0F);
                    break;
                case "forge_sentinel":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.16F, 0.72F, 0.0F, 0.28F, -0.62F);
                    break;
                case "gear_hound":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.18F, 0.18F, 0.0F, 0.42F, -0.78F);
                    break;
                case "rust_golem":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.72F, 0.16F, 0.72F, 0.0F, 0.88F, 0.0F);
                    break;
                case "clockwork_archer":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.72F, 0.08F, 0.08F, 0.0F, 0.12F, -0.58F);
                    break;
                case "tunnel_stalker":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.10F, 0.42F, 0.10F, 0.0F, 0.12F, 0.82F);
                    break;
                case "burrower":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.18F, 0.58F, 0.0F, -0.30F, 0.64F);
                    break;
                case "cave_leaper":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.14F, 0.14F, 0.0F, 0.58F, -0.66F);
                    break;
                case "crystal_crawler":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.72F, 0.18F, 0.0F, 0.42F, 0.0F);
                    break;
                case "deep_maw":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.68F, 0.12F, 0.16F, 0.0F, -0.18F, 0.78F);
                    break;
                case "blight_wolf":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.18F, 0.54F, 0.0F, 0.40F, -0.78F);
                    break;
                case "thorn_beast":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.82F, 0.12F, 0.0F, 0.62F, 0.0F);
                    break;
                case "corrupted_treant":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.82F, 0.18F, 0.0F, 0.98F, -0.22F);
                    break;
                case "bandit":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.62F, 0.10F, 0.10F, 0.0F, 0.30F, -0.52F);
                    break;
                case "relic_hunter":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.62F, 0.14F, 0.52F, 0.22F, -0.18F);
                    break;
                case "mercenary":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.58F, 0.14F, 0.54F, 0.0F, 0.18F, 0.0F);
                    break;
                case "outlaw_captain":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.64F, 0.12F, 0.64F, 0.0F, 0.98F, 0.0F);
                    break;
                case "cultist":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.68F, 0.12F, 0.0F, -0.42F, 0.0F);
                    break;
                case "void_manta":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.12F, 0.68F, 0.0F, 0.0F, 0.62F);
                    break;
                default:
                    break;
            }
        }

        /**
         * Adds a recognisable silhouette feature to each archetype. These are still
         * procedural low-poly models, but bosses no longer rely on body-shape alone.
         */
        private void renderSignature(MatrixStack matrices, IVertexBuilder buffer, int light, int overlay) {
            switch (archetypeId) {
                case "hollow_king":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.72F, 0.12F, -0.48F, 0.72F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.72F, 0.12F, 0.48F, 0.72F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.72F, 0.12F, 0.18F, 0.0F, 1.10F, 0.0F);
                    break;
                case "ironbound_warden":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.42F, 0.48F, 0.62F, -0.62F, 0.42F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.42F, 0.48F, 0.62F, 0.62F, 0.42F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.62F, 0.18F, 0.0F, 0.18F, -0.58F);
                    break;
                case "broodmother":
                    for (int side = -1; side <= 1; side += 2) {
                        cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.72F, 0.16F, side * 0.72F, 0.1F, -0.35F);
                        cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.72F, 0.16F, side * 0.72F, 0.1F, 0.35F);
                    }
                    break;
                case "astral_engine":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 1.35F, 0.18F, 0.0F, 0.0F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.95F, 0.14F, 0.14F, 0.0F, 0.15F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.14F, 0.95F, 0.0F, 0.15F, 0.0F);
                    break;
                case "rootbound":
                    for (int side = -1; side <= 1; side += 2) {
                        cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.85F, 0.16F, side * 0.48F, 0.68F, 0.0F);
                        cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.65F, 0.16F, side * 0.30F, -0.62F, 0.0F);
                    }
                    break;
                case "ashen_tyrant":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.65F, 0.16F, -0.48F, 0.82F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.65F, 0.16F, 0.48F, 0.82F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.34F, 0.18F, 0.34F, 0.0F, 0.25F, -0.48F);
                    break;
                case "crystal_devourer":
                    for (int side = -1; side <= 1; side += 2) {
                        cube(matrices, buffer, light, overlay, ar, ag, ab, 0.22F, 0.82F, 0.22F, side * 0.62F, 0.38F, -0.18F);
                        cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.62F, 0.18F, side * 0.44F, 0.38F, 0.48F);
                    }
                    break;
                case "drowned_sovereign":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.82F, 0.12F, 0.18F, 0.0F, 1.0F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.48F, 0.12F, -0.42F, 0.78F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.48F, 0.12F, 0.42F, 0.78F, 0.0F);
                    break;
                case "rift_monarch":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.88F, 0.12F, -0.42F, 0.88F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.88F, 0.12F, 0.42F, 0.88F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.72F, 0.12F, 0.12F, 0.0F, 1.32F, 0.0F);
                    break;
                case "rift_guardian":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.52F, 0.18F, 0.72F, -0.55F, 0.52F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.52F, 0.18F, 0.72F, 0.55F, 0.52F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.22F, 0.22F, 0.22F, 0.0F, 0.22F, -0.62F);
                    break;
                case "the_first_smith":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.30F, 0.68F, 0.30F, -0.62F, 0.42F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.30F, 0.68F, 0.30F, 0.62F, 0.42F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.82F, 0.20F, 0.52F, 0.0F, 0.12F, -0.58F);
                    break;
                case "crypt_archer":
                case "clockwork_archer":
                case "relic_hunter":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.10F, 1.05F, 0.10F, 0.48F, 0.0F, -0.2F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.56F, 0.10F, 0.10F, 0.0F, 0.28F, -0.2F);
                    break;
                case "grave_knight":
                case "mercenary":
                case "outlaw_captain":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.72F, 0.20F, 0.48F, 0.0F, 0.55F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.12F, 0.62F, 0.12F, -0.42F, 0.85F, 0.0F);
                    break;
                case "rift_wraith":
                case "voidling":
                case "end_stalker":
                case "void_manta":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.18F, 0.18F, -0.22F, 0.32F, -0.36F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.18F, 0.18F, 0.18F, 0.22F, 0.32F, -0.36F);
                    break;
                case "gear_hound":
                case "rust_golem":
                case "iron_husk":
                case "forge_sentinel":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.42F, 0.30F, 0.42F, -0.46F, 0.25F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.42F, 0.30F, 0.42F, 0.46F, 0.25F, 0.0F);
                    break;
                case "blight_wolf":
                case "thorn_beast":
                case "corrupted_treant":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.72F, 0.14F, -0.50F, 0.32F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.72F, 0.14F, 0.50F, 0.32F, 0.0F);
                    break;
                case "ash_walker":
                case "ashfiend":
                case "obsidian_brute":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.20F, 0.52F, 0.20F, -0.52F, 0.48F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.20F, 0.52F, 0.20F, 0.52F, 0.48F, 0.0F);
                    break;
                case "tunnel_stalker":
                case "burrower":
                case "cave_leaper":
                case "crystal_crawler":
                case "deep_maw":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.58F, 0.16F, -0.54F, 0.22F, 0.0F);
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.16F, 0.58F, 0.16F, 0.54F, 0.22F, 0.0F);
                    break;
                case "bone_reaver":
                case "bandit":
                case "cultist":
                    cube(matrices, buffer, light, overlay, ar, ag, ab, 0.14F, 0.52F, 0.14F, -0.48F, 0.45F, 0.0F);
                    break;
                default:
                    break;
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
