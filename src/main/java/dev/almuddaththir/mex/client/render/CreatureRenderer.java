package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.entity.BossArchetypes;
import dev.almuddaththir.mex.entity.MexCreatureEntity;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Renderer for every MEX creature.
 *
 * <p>The model is {@link CreatureModel}: a per-family skeleton with real animation. This
 * renderer only supplies the texture and the whole-entity transform (size, boss scale, hurt
 * flash assist for bosses and the deathsplosion shrink).</p>
 */
public class CreatureRenderer extends MobRenderer<MexCreatureEntity, CreatureModel> {
    private static final ResourceLocation FALLBACK =
        new ResourceLocation("mex", "textures/entity/creature_base.png");
    private static final Map<String, ResourceLocation> TEXTURES = new ConcurrentHashMap<>();

    public CreatureRenderer(EntityRendererManager manager) {
        super(manager, new CreatureModel(), 0.3F);
    }

    @Override
    public ResourceLocation getEntityTexture(MexCreatureEntity entity) {
        String id = entity.getArchetypeId();
        if (id == null || id.isEmpty()) {
            return FALLBACK;
        }
        return TEXTURES.computeIfAbsent(id,
            key -> new ResourceLocation("mex", "textures/entity/" + key + ".png"));
    }

    @Override
    protected void preRenderCallback(MexCreatureEntity entity, MatrixStack matrices,
                                     float partialTick) {
        boolean boss = BossArchetypes.isBoss(entity.getArchetypeId());
        // The rig is authored around a 1.9-block humanoid; creatures scale with their hitbox
        // height so a hound stays low and a brute towers, without editing every rig.
        float height = entity.getHeight();
        float scale = MathHelper.clamp(height / 1.9F, 0.55F, 1.9F) * (boss ? 1.35F : 1.0F);
        matrices.scale(scale, scale, scale);
        if (entity.isStaggered()) {
            matrices.translate(0.0D, -0.06D, 0.0D);
            matrices.scale(1.05F, 0.95F, 1.05F);
        }
        if (entity.deathTime > 0) {
            // Collapse: sink and flatten over the twenty death ticks.
            float t = MathHelper.clamp(entity.deathTime / 20.0F, 0.0F, 1.0F);
            matrices.translate(0.0D, -0.18D * t, 0.0D);
            matrices.scale(1.0F + 0.18F * t, 1.0F - 0.32F * t, 1.0F + 0.18F * t);
        }
    }

    @Override
    protected float getDeathMaxRotation(MexCreatureEntity entity) {
        // The death is animated by the model and the transform above; do not also spin it flat.
        return 0.0F;
    }
}
