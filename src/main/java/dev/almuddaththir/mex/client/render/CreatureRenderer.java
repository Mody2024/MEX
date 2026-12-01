package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.almuddaththir.mex.entity.BossArchetypes;
import dev.almuddaththir.mex.entity.MexCreatureEntity;
import dev.almuddaththir.mex.entity.MobArchetype;
import dev.almuddaththir.mex.entity.MobArchetypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Renderer for every MEX creature and boss.
 *
 * <p>Each of the nine body shapes ({@code humanoid, quad, blob, wraith, brute, maw, manta,
 * tall, beast}) is built as a real model hierarchy with its own pivots - separate head,
 * torso, arm, leg, thigh/shin, wing, tail and jaw parts - instead of one generic block that
 * is recoloured per creature. Per-creature detail parts (held weapons, pauldrons, chest
 * plates, horns, back spikes, boss crowns) hang off the matching pivot, so they move with
 * the limb that carries them.</p>
 *
 * <p>Colour comes from a dedicated 64x64 texture per archetype (see
 * {@code tools/gen_entity_textures.py}): a 2x2 atlas of primary, accent, dark and glow
 * tiles, each filled with a shape-appropriate pattern (hide, plates, scales, chitin,
 * cloth, membrane). Parts select their tile through the model texture offset, so a
 * creature's surface detail and palette are baked into its own texture rather than tinted
 * at runtime.</p>
 *
 * <p>Animation covers idle (breathing, head tracking, hovering), walking (limb swing, knee
 * bend, wing flap, tail sway), attacking (swing-progress driven arm, jaw and body poses),
 * hurt recoil, stagger, and death (the whole rig tips over around the feet). Eyes, gems and
 * boss regalia are drawn in a second pass with full-bright light so they glow without
 * shaders or resource packs.</p>
 */
public class CreatureRenderer extends MobRenderer<MexCreatureEntity, CreatureRenderer.CreatureModel> {
    /** Full-bright packed light (block 15 / sky 15) used for the glow pass. */
    static final int GLOW_LIGHT = 0xF000F0;

    private final String archetypeId;
    private final ResourceLocation texture;

    public CreatureRenderer(EntityRendererManager manager, String archetypeId) {
        super(manager, new CreatureModel(archetypeId), shadowSize(archetypeId));
        this.archetypeId = archetypeId;
        this.texture = new ResourceLocation("mex", "textures/entity/" + archetypeId + ".png");
    }

    private static float shadowSize(String archetypeId) {
        MobArchetype archetype = MobArchetypes.get(archetypeId);
        double width = archetype == null ? 0.6D : archetype.width;
        return (float) Math.max(0.25D, width * 0.62D);
    }

    public String getArchetypeId() {
        return archetypeId;
    }

    @Override
    public ResourceLocation getEntityTexture(MexCreatureEntity entity) {
        return texture;
    }

    @Override
    protected void preRenderCallback(MexCreatureEntity entity, MatrixStack matrices, float partialTick) {
        MobArchetype archetype = entity.getArchetype();
        if (archetype == null) {
            return;
        }
        // Rigs are authored at vanilla biped scale (32 px tall, which the renderer's own
        // 0.9375 factor turns into 1.875 blocks), so scale to the archetype's real height.
        float scale = Math.max(0.35F, (float) (archetype.height / 1.875D));
        if (entity.isChild()) {
            scale *= 0.55F;
        }
        matrices.scale(scale, scale, scale);
    }

    /** A detail part that must follow another part's rotation (it lives in the glow pass). */
    private static final class Attached {
        final ModelRenderer part;
        final ModelRenderer parent;

        Attached(ModelRenderer part, ModelRenderer parent) {
            this.part = part;
            this.parent = parent;
        }
    }

    /** Procedural rig: built once per archetype from its body shape, palette and role. */
    public static class CreatureModel extends EntityModel<MexCreatureEntity> {
        public static final String[] SHAPES = {
            "humanoid", "quad", "blob", "wraith", "brute", "maw", "manta", "tall", "beast"
        };

        /** Texture atlas tile origins (64x64 texture, 32x32 tiles). */
        private static final int PRIMARY_X = 0;
        private static final int PRIMARY_Y = 0;
        private static final int ACCENT_X = 32;
        private static final int ACCENT_Y = 0;
        private static final int DARK_X = 0;
        private static final int DARK_Y = 32;
        private static final int GLOW_X = 32;
        private static final int GLOW_Y = 32;

        private static final float PI = (float) Math.PI;

        private final MobArchetype archetype;
        private final boolean boss;
        private final ModelRenderer root = new ModelRenderer(this, PRIMARY_X, PRIMARY_Y);
        private final ModelRenderer glowRoot = new ModelRenderer(this, GLOW_X, GLOW_Y);
        private final List<Attached> attached = new ArrayList<>();
        private final Map<ModelRenderer, ModelRenderer> glowProxies = new HashMap<>();
        private boolean hasGlow;

        private ModelRenderer head;
        private ModelRenderer jaw;
        private ModelRenderer body;
        private ModelRenderer armLeft;
        private ModelRenderer armRight;
        private ModelRenderer wingLeft;
        private ModelRenderer wingRight;
        private ModelRenderer tail;
        private final List<ModelRenderer> legs = new ArrayList<>();
        private final List<ModelRenderer> shins = new ArrayList<>();

        public CreatureModel(String archetypeId) {
            this.archetype = MobArchetypes.get(archetypeId);
            this.boss = BossArchetypes.isBoss(archetypeId);
            // Both roots are pure transforms. They carry a zero-size box so that every
            // ModelRenderer implementation renders their children regardless of whether it
            // gates the child pass on a non-empty cube list.
            root.addBox(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            glowRoot.addBox(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            build();
        }

        // ------------------------------------------------------------ rig build

        private void build() {
            String shape = archetype == null || archetype.bodyShape == null
                ? "humanoid" : archetype.bodyShape;
            if ("quad".equals(shape)) {
                buildQuad();
            } else if ("blob".equals(shape)) {
                buildBlob();
            } else if ("wraith".equals(shape)) {
                buildWraith();
            } else if ("brute".equals(shape)) {
                buildBrute();
            } else if ("maw".equals(shape)) {
                buildMaw();
            } else if ("manta".equals(shape)) {
                buildManta();
            } else if ("tall".equals(shape)) {
                buildTall();
            } else if ("beast".equals(shape)) {
                buildBeast();
            } else {
                buildHumanoid();
            }
            addArchetypeDetails();
            if (boss) {
                addBossRegalia();
            }
        }

        private ModelRenderer pivot(float x, float y, float z, int tileX, int tileY) {
            ModelRenderer box = new ModelRenderer(this, tileX, tileY);
            box.setRotationPoint(x, y, z);
            root.addChild(box);
            return box;
        }

        private ModelRenderer child(ModelRenderer parent, float x, float y, float z,
                                    int tileX, int tileY) {
            ModelRenderer box = new ModelRenderer(this, tileX, tileY);
            box.setRotationPoint(x, y, z);
            parent.addChild(box);
            return box;
        }

        /**
         * A glowing detail that follows {@code parent}: it is parented to the glow pass root
         * (so it can be drawn full-bright) and copies its parent's rotation every frame, with
         * the box authored in the parent's local frame.
         */
        private ModelRenderer glowChild(ModelRenderer parent, float x, float y, float z) {
            ModelRenderer proxy = glowProxies.get(parent);
            if (proxy == null) {
                proxy = new ModelRenderer(this, GLOW_X, GLOW_Y);
                proxy.setRotationPoint(parent.rotationPointX, parent.rotationPointY,
                    parent.rotationPointZ);
                glowRoot.addChild(proxy);
                attached.add(new Attached(proxy, parent));
                glowProxies.put(parent, proxy);
                hasGlow = true;
            }
            ModelRenderer box = new ModelRenderer(this, GLOW_X, GLOW_Y);
            box.setRotationPoint(x, y, z);
            proxy.addChild(box);
            return box;
        }

        /** Two emissive eyes on the front (-Z) of the head. */
        private void eyes(ModelRenderer headBox, float spread, float y, float z, float size) {
            ModelRenderer left = glowChild(headBox, -spread, y, z);
            left.addBox(-size / 2.0F, -size / 2.0F, -0.5F, size, size, 1.0F);
            ModelRenderer right = glowChild(headBox, spread, y, z);
            right.addBox(-size / 2.0F, -size / 2.0F, -0.5F, size, size, 1.0F);
        }

        private void buildHumanoid() {
            head = pivot(0.0F, 0.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F);
            eyes(head, 2.2F, -4.0F, -4.1F, 1.6F);

            body = pivot(0.0F, 0.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F);

            armRight = pivot(-5.0F, 2.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armRight.addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F);
            armLeft = pivot(5.0F, 2.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armLeft.addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F);

            addLeg(-1.9F, 12.0F, 0.0F, 4.0F, 12.0F, 4.0F);
            addLeg(1.9F, 12.0F, 0.0F, 4.0F, 12.0F, 4.0F);
        }

        private void buildQuad() {
            body = pivot(0.0F, 12.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-4.0F, -4.0F, -8.0F, 8.0F, 8.0F, 16.0F);

            head = pivot(0.0F, 12.0F, -8.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-3.0F, -3.0F, -6.0F, 6.0F, 6.0F, 6.0F);
            ModelRenderer snout = child(head, 0.0F, 0.0F, -6.0F, DARK_X, DARK_Y);
            snout.addBox(-1.5F, -1.5F, -2.0F, 3.0F, 3.0F, 2.0F);
            eyes(head, 1.8F, -1.0F, -6.1F, 1.4F);

            tail = pivot(0.0F, 10.0F, 8.0F, DARK_X, DARK_Y);
            tail.addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 7.0F);

            addLeg(-2.6F, 16.0F, -5.0F, 3.0F, 8.0F, 3.0F);
            addLeg(2.6F, 16.0F, -5.0F, 3.0F, 8.0F, 3.0F);
            addLeg(-2.6F, 16.0F, 5.0F, 3.0F, 8.0F, 3.0F);
            addLeg(2.6F, 16.0F, 5.0F, 3.0F, 8.0F, 3.0F);
        }

        private void buildBlob() {
            body = pivot(0.0F, 16.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-5.0F, -4.0F, -5.0F, 10.0F, 8.0F, 10.0F);
            ModelRenderer crown = child(body, 0.0F, -4.0F, 0.0F, ACCENT_X, ACCENT_Y);
            crown.addBox(-3.0F, -2.0F, -3.0F, 6.0F, 2.0F, 6.0F);
            head = child(body, 0.0F, 0.0F, -5.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 3.0F);
            eyes(head, 1.8F, -1.0F, -3.1F, 1.5F);
            addLeg(-3.0F, 20.0F, -3.0F, 2.5F, 4.0F, 2.5F);
            addLeg(3.0F, 20.0F, -3.0F, 2.5F, 4.0F, 2.5F);
            addLeg(-3.0F, 20.0F, 3.0F, 2.5F, 4.0F, 2.5F);
            addLeg(3.0F, 20.0F, 3.0F, 2.5F, 4.0F, 2.5F);
        }

        private void buildWraith() {
            head = pivot(0.0F, 0.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F);
            ModelRenderer hood = child(head, 0.0F, -1.0F, 0.5F, DARK_X, DARK_Y);
            hood.addBox(-3.6F, -6.6F, -3.0F, 7.2F, 7.2F, 6.4F);
            eyes(head, 1.6F, -3.0F, -3.1F, 1.4F);

            body = pivot(0.0F, 6.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-3.0F, 0.0F, -3.0F, 6.0F, 12.0F, 6.0F);
            ModelRenderer skirt = child(body, 0.0F, 12.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            skirt.addBox(-4.5F, 0.0F, -4.5F, 9.0F, 12.0F, 9.0F);
            ModelRenderer tatters = child(skirt, 0.0F, 12.0F, 0.0F, DARK_X, DARK_Y);
            tatters.addBox(-5.5F, 0.0F, -5.5F, 11.0F, 6.0F, 11.0F);

            armRight = pivot(-4.0F, 8.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armRight.addBox(-1.5F, 0.0F, -1.5F, 3.0F, 10.0F, 3.0F);
            armLeft = pivot(4.0F, 8.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armLeft.addBox(-1.5F, 0.0F, -1.5F, 3.0F, 10.0F, 3.0F);
        }

        private void buildBrute() {
            head = pivot(0.0F, -4.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F);
            eyes(head, 1.7F, -3.0F, -3.1F, 1.5F);

            body = pivot(0.0F, 0.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-6.0F, -2.0F, -4.0F, 12.0F, 14.0F, 8.0F);

            ModelRenderer shoulderRight = pivot(-7.0F, -2.0F, 0.0F, ACCENT_X, ACCENT_Y);
            shoulderRight.addBox(-3.0F, -3.0F, -5.0F, 6.0F, 6.0F, 10.0F);
            ModelRenderer shoulderLeft = pivot(7.0F, -2.0F, 0.0F, ACCENT_X, ACCENT_Y);
            shoulderLeft.addBox(-3.0F, -3.0F, -5.0F, 6.0F, 6.0F, 10.0F);

            armRight = pivot(-8.0F, 0.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armRight.addBox(-2.0F, 0.0F, -3.0F, 5.0F, 18.0F, 6.0F);
            ModelRenderer fistRight = child(armRight, 0.5F, 18.0F, 0.0F, DARK_X, DARK_Y);
            fistRight.addBox(-3.0F, 0.0F, -3.5F, 6.0F, 5.0F, 7.0F);
            armLeft = pivot(8.0F, 0.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armLeft.addBox(-3.0F, 0.0F, -3.0F, 5.0F, 18.0F, 6.0F);
            ModelRenderer fistLeft = child(armLeft, -0.5F, 18.0F, 0.0F, DARK_X, DARK_Y);
            fistLeft.addBox(-3.0F, 0.0F, -3.5F, 6.0F, 5.0F, 7.0F);

            addLeg(-3.0F, 12.0F, 0.0F, 5.0F, 12.0F, 5.0F);
            addLeg(3.0F, 12.0F, 0.0F, 5.0F, 12.0F, 5.0F);
        }

        private void buildMaw() {
            body = pivot(0.0F, 14.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-7.0F, -6.0F, -6.0F, 14.0F, 12.0F, 12.0F);

            head = pivot(0.0F, 10.0F, -6.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-5.0F, -3.0F, -4.0F, 10.0F, 6.0F, 8.0F);
            eyes(head, 2.6F, -1.5F, -4.1F, 1.8F);
            for (int i = 0; i < 4; i++) {
                ModelRenderer tooth = child(head, -3.0F + i * 2.0F, 3.0F, -3.4F,
                    ACCENT_X, ACCENT_Y);
                tooth.addBox(-0.5F, 0.0F, -0.5F, 1.0F, 1.6F, 1.0F);
            }

            jaw = pivot(0.0F, 13.0F, -5.0F, DARK_X, DARK_Y);
            jaw.addBox(-4.5F, -1.0F, -3.0F, 9.0F, 3.0F, 7.0F);
            for (int i = 0; i < 3; i++) {
                ModelRenderer tooth = child(jaw, -2.5F + i * 2.5F, -1.0F, -2.6F,
                    ACCENT_X, ACCENT_Y);
                tooth.addBox(-0.5F, -1.6F, -0.5F, 1.0F, 1.6F, 1.0F);
            }

            addLeg(-5.0F, 18.0F, -4.0F, 3.0F, 6.0F, 3.0F);
            addLeg(5.0F, 18.0F, -4.0F, 3.0F, 6.0F, 3.0F);
            addLeg(-5.0F, 18.0F, 4.0F, 3.0F, 6.0F, 3.0F);
            addLeg(5.0F, 18.0F, 4.0F, 3.0F, 6.0F, 3.0F);
        }

        private void buildManta() {
            body = pivot(0.0F, 12.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-2.0F, -2.0F, -8.0F, 4.0F, 4.0F, 16.0F);

            head = pivot(0.0F, 12.0F, -8.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-2.0F, -2.0F, -4.0F, 4.0F, 4.0F, 4.0F);
            eyes(head, 1.2F, -0.5F, -4.1F, 1.2F);

            wingLeft = pivot(2.0F, 12.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            wingLeft.addBox(0.0F, -1.0F, -7.0F, 12.0F, 2.0F, 14.0F);
            wingRight = pivot(-2.0F, 12.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            wingRight.addBox(-12.0F, -1.0F, -7.0F, 12.0F, 2.0F, 14.0F);
            ModelRenderer tipLeft = child(wingLeft, 12.0F, 0.0F, 0.0F, ACCENT_X, ACCENT_Y);
            tipLeft.addBox(0.0F, -0.8F, -4.0F, 6.0F, 1.6F, 8.0F);
            ModelRenderer tipRight = child(wingRight, -12.0F, 0.0F, 0.0F, ACCENT_X, ACCENT_Y);
            tipRight.addBox(-6.0F, -0.8F, -4.0F, 6.0F, 1.6F, 8.0F);

            tail = pivot(0.0F, 12.0F, 8.0F, DARK_X, DARK_Y);
            tail.addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 9.0F);
        }

        private void buildTall() {
            head = pivot(0.0F, -4.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-2.5F, -6.0F, -2.5F, 5.0F, 6.0F, 5.0F);
            eyes(head, 1.4F, -3.0F, -2.6F, 1.3F);

            body = pivot(0.0F, 12.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-3.0F, -16.0F, -2.0F, 6.0F, 16.0F, 4.0F);

            armRight = pivot(-3.5F, -2.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armRight.addBox(-1.5F, 0.0F, -1.5F, 3.0F, 18.0F, 3.0F);
            armLeft = pivot(3.5F, -2.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armLeft.addBox(-1.5F, 0.0F, -1.5F, 3.0F, 18.0F, 3.0F);

            addLeg(-1.8F, 12.0F, 0.0F, 3.6F, 12.0F, 3.6F);
            addLeg(1.8F, 12.0F, 0.0F, 3.6F, 12.0F, 3.6F);
        }

        private void buildBeast() {
            head = pivot(0.0F, -2.0F, -1.0F, PRIMARY_X, PRIMARY_Y);
            head.addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F);
            ModelRenderer snout = child(head, 0.0F, -1.0F, -3.0F, DARK_X, DARK_Y);
            snout.addBox(-2.0F, -1.0F, -2.0F, 4.0F, 3.0F, 2.0F);
            eyes(head, 1.7F, -3.5F, -3.1F, 1.4F);

            body = pivot(0.0F, 8.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            body.addBox(-5.0F, -10.0F, -4.0F, 10.0F, 10.0F, 8.0F);

            armRight = pivot(-6.0F, -1.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armRight.addBox(-2.0F, 0.0F, -2.0F, 4.0F, 20.0F, 4.0F);
            ModelRenderer clawRight = child(armRight, 0.0F, 20.0F, -0.5F, DARK_X, DARK_Y);
            clawRight.addBox(-1.5F, 0.0F, -1.5F, 3.0F, 3.0F, 3.0F);
            armLeft = pivot(6.0F, -1.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            armLeft.addBox(-2.0F, 0.0F, -2.0F, 4.0F, 20.0F, 4.0F);
            ModelRenderer clawLeft = child(armLeft, 0.0F, 20.0F, -0.5F, DARK_X, DARK_Y);
            clawLeft.addBox(-1.5F, 0.0F, -1.5F, 3.0F, 3.0F, 3.0F);

            // Digitigrade legs: thigh plus shin so the knee bends while walking.
            ModelRenderer thighRight = pivot(-3.0F, 8.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            thighRight.addBox(-2.5F, 0.0F, -3.0F, 5.0F, 8.0F, 6.0F);
            ModelRenderer shinRight = child(thighRight, 0.0F, 8.0F, 0.0F, DARK_X, DARK_Y);
            shinRight.addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F);
            ModelRenderer thighLeft = pivot(3.0F, 8.0F, 0.0F, PRIMARY_X, PRIMARY_Y);
            thighLeft.addBox(-2.5F, 0.0F, -3.0F, 5.0F, 8.0F, 6.0F);
            ModelRenderer shinLeft = child(thighLeft, 0.0F, 8.0F, 0.0F, DARK_X, DARK_Y);
            shinLeft.addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F);
            legs.add(thighRight);
            legs.add(thighLeft);
            shins.add(shinRight);
            shins.add(shinLeft);
        }

        private void addLeg(float x, float y, float z, float width, float height, float depth) {
            ModelRenderer leg = pivot(x, y, z, DARK_X, DARK_Y);
            leg.addBox(-width / 2.0F, 0.0F, -depth / 2.0F, width, height, depth);
            legs.add(leg);
        }

        // ------------------------------------------- per-creature detail parts

        private static final Set<String> WEAPON_HOLDERS = new HashSet<>();
        private static final Set<String> ARMOURED = new HashSet<>();
        private static final Set<String> HORNED = new HashSet<>();
        private static final Set<String> SPIKED = new HashSet<>();

        static {
            WEAPON_HOLDERS.add("hollow_soldier");
            WEAPON_HOLDERS.add("grave_knight");
            WEAPON_HOLDERS.add("bone_reaver");
            WEAPON_HOLDERS.add("bandit");
            WEAPON_HOLDERS.add("mercenary");
            WEAPON_HOLDERS.add("outlaw_captain");
            WEAPON_HOLDERS.add("cultist");
            WEAPON_HOLDERS.add("ash_walker");
            WEAPON_HOLDERS.add("clockwork_archer");
            WEAPON_HOLDERS.add("crypt_archer");
            WEAPON_HOLDERS.add("relic_hunter");
            WEAPON_HOLDERS.add("iron_husk");
            WEAPON_HOLDERS.add("hollow_king");
            WEAPON_HOLDERS.add("drowned_sovereign");
            WEAPON_HOLDERS.add("the_first_smith");

            ARMOURED.add("grave_knight");
            ARMOURED.add("iron_husk");
            ARMOURED.add("forge_sentinel");
            ARMOURED.add("rust_golem");
            ARMOURED.add("ironbound_warden");
            ARMOURED.add("the_first_smith");
            ARMOURED.add("hollow_king");
            ARMOURED.add("mercenary");
            ARMOURED.add("outlaw_captain");
            ARMOURED.add("drowned_sovereign");

            HORNED.add("bone_reaver");
            HORNED.add("rift_wraith");
            HORNED.add("end_stalker");
            HORNED.add("ash_walker");
            HORNED.add("ashfiend");
            HORNED.add("ashen_tyrant");
            HORNED.add("hollow_king");
            HORNED.add("drowned_sovereign");
            HORNED.add("rift_guardian");
            HORNED.add("rift_monarch");
            HORNED.add("crystal_crawler");
            HORNED.add("crystal_devourer");
            HORNED.add("corrupted_treant");
            HORNED.add("rootbound");
            HORNED.add("thorn_beast");
            HORNED.add("blight_wolf");
            HORNED.add("gear_hound");
            HORNED.add("tunnel_stalker");
            HORNED.add("obsidian_brute");

            SPIKED.add("crystal_crawler");
            SPIKED.add("crystal_devourer");
            SPIKED.add("thorn_beast");
            SPIKED.add("corrupted_treant");
            SPIKED.add("rootbound");
            SPIKED.add("astral_engine");
            SPIKED.add("rift_guardian");
            SPIKED.add("ashfiend");
            SPIKED.add("obsidian_brute");
            SPIKED.add("deep_maw");
            SPIKED.add("broodmother");
        }

        private void addArchetypeDetails() {
            String id = archetype == null ? "" : archetype.id;
            if (head != null && HORNED.contains(id)) {
                addHorns(head);
            }
            if (body != null && SPIKED.contains(id)) {
                addBackSpikes(body);
            }
            if (body != null && ARMOURED.contains(id)) {
                addArmour(body);
            }
            if (armRight != null && WEAPON_HOLDERS.contains(id)) {
                addHeldWeapon(armRight);
            }
        }

        private void addHorns(ModelRenderer headBox) {
            ModelRenderer left = child(headBox, 2.4F, -5.0F, 0.0F, ACCENT_X, ACCENT_Y);
            left.addBox(-0.8F, -4.0F, -0.8F, 1.6F, 4.0F, 1.6F);
            left.rotateAngleZ = -0.35F;
            ModelRenderer right = child(headBox, -2.4F, -5.0F, 0.0F, ACCENT_X, ACCENT_Y);
            right.addBox(-0.8F, -4.0F, -0.8F, 1.6F, 4.0F, 1.6F);
            right.rotateAngleZ = 0.35F;
        }

        private void addBackSpikes(ModelRenderer bodyBox) {
            for (int i = 0; i < 3; i++) {
                ModelRenderer spike = child(bodyBox, 0.0F, -2.0F + i * 3.0F, 3.6F,
                    ACCENT_X, ACCENT_Y);
                spike.addBox(-0.8F, -3.0F, -0.8F, 1.6F, 3.4F, 1.6F);
            }
        }

        private void addArmour(ModelRenderer bodyBox) {
            ModelRenderer chest = child(bodyBox, 0.0F, 2.0F, -2.6F, ACCENT_X, ACCENT_Y);
            chest.addBox(-4.4F, -1.0F, -0.8F, 8.8F, 6.0F, 1.6F);
            ModelRenderer belt = child(bodyBox, 0.0F, 8.0F, -2.2F, DARK_X, DARK_Y);
            belt.addBox(-4.2F, 0.0F, -0.6F, 8.4F, 1.6F, 1.2F);
        }

        private void addHeldWeapon(ModelRenderer arm) {
            // Grip, guard and blade in the right hand; the whole thing swings with the arm.
            ModelRenderer grip = child(arm, 0.5F, 10.0F, -1.0F, DARK_X, DARK_Y);
            grip.addBox(-0.6F, -1.0F, -0.6F, 1.2F, 4.0F, 1.2F);
            ModelRenderer guard = child(grip, 0.0F, -1.2F, 0.0F, ACCENT_X, ACCENT_Y);
            guard.addBox(-2.2F, -0.5F, -0.5F, 4.4F, 1.0F, 1.0F);
            ModelRenderer blade = child(grip, 0.0F, -12.0F, 0.0F, ACCENT_X, ACCENT_Y);
            blade.addBox(-0.7F, 0.0F, -0.4F, 1.4F, 11.0F, 0.8F);
            ModelRenderer tip = child(blade, 0.0F, -1.6F, 0.0F, ACCENT_X, ACCENT_Y);
            tip.addBox(-0.4F, 0.0F, -0.3F, 0.8F, 1.6F, 0.6F);
        }

        private void addBossRegalia() {
            if (head == null) {
                return;
            }
            // Crown / halo above the head and a glowing mantle, drawn in the glow pass so
            // bosses are identifiable at arena distance without shaders.
            ModelRenderer crown = glowChild(head, 0.0F, -8.0F, 0.0F);
            crown.addBox(-3.4F, -1.0F, -3.4F, 6.8F, 1.6F, 6.8F);
            for (int i = 0; i < 4; i++) {
                float angle = (float) (i * Math.PI / 2.0D);
                ModelRenderer spike = child(crown,
                    (float) Math.sin(angle) * 2.6F, -2.6F, (float) Math.cos(angle) * 2.6F,
                    GLOW_X, GLOW_Y);
                spike.addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.4F, 1.0F);
            }
            if (body != null) {
                ModelRenderer mantle = glowChild(body, 0.0F, -1.0F, 0.0F);
                mantle.addBox(-5.6F, -1.6F, -4.6F, 11.2F, 2.4F, 9.2F);
            }
        }

        // ---------------------------------------------------------- animation

        @Override
        public void setRotationAngles(MexCreatureEntity entity, float limbSwing, float limbSwingAmount,
                                      float ageInTicks, float netHeadYaw, float headPitch) {
            root.rotateAngleX = 0.0F;
            root.rotateAngleY = 0.0F;
            root.rotateAngleZ = 0.0F;
            root.rotationPointY = 0.0F;

            String shape = archetype == null ? "humanoid" : archetype.bodyShape;
            boolean flyer = "manta".equals(shape) || "wraith".equals(shape);
            float swing = MathHelper.cos(limbSwing * 0.6662F) * limbSwingAmount;
            float swingOpposite = MathHelper.cos(limbSwing * 0.6662F + PI) * limbSwingAmount;
            float attack = entity.getSwingProgress(1.0F);
            float attackWave = MathHelper.sin(attack * PI);
            float hurt = entity.maxHurtTime > 0
                ? MathHelper.clamp((float) entity.hurtTime / (float) entity.maxHurtTime, 0.0F, 1.0F)
                : 0.0F;
            float death = MathHelper.clamp(((float) entity.deathTime + 1.0F) / 20.0F, 0.0F, 1.0F);
            float stagger = entity.isStaggered() ? 1.0F : 0.0F;

            // Death: tip the whole rig over around the feet.
            root.rotateAngleZ = death * death * (PI / 2.0F);

            // Idle: breathing, and hovering for the shapes that do not walk.
            root.rotationPointY = flyer
                ? MathHelper.sin(ageInTicks * 0.16F) * 1.8F - 2.0F
                : MathHelper.sin(ageInTicks * 0.11F) * 0.15F;

            if (head != null) {
                head.rotateAngleY = netHeadYaw * ((float) Math.PI / 180.0F);
                head.rotateAngleX = headPitch * ((float) Math.PI / 180.0F);
                if (hurt > 0.0F) {
                    head.rotateAngleX -= hurt * 0.55F;
                }
                if (stagger > 0.0F) {
                    head.rotateAngleX += 0.35F;
                }
            }

            if (body != null) {
                body.rotateAngleX = MathHelper.sin(ageInTicks * 0.11F) * 0.02F * limbSwingAmount
                    + attackWave * 0.12F - stagger * 0.18F - hurt * 0.22F;
            }

            int legCount = legs.size();
            for (int i = 0; i < legCount; i++) {
                float phase = (i % 2 == 0) ? swing : swingOpposite;
                if (legCount == 4) {
                    // Quadrupeds move in diagonal pairs.
                    phase = ((i == 0) || (i == 3)) ? swing : swingOpposite;
                }
                legs.get(i).rotateAngleX = phase * 1.1F + stagger * 0.35F;
            }
            for (int i = 0; i < shins.size(); i++) {
                float phase = (i % 2 == 0) ? swing : swingOpposite;
                shins.get(i).rotateAngleX = Math.max(0.0F, -phase) * 0.9F;
            }

            if (armRight != null) {
                armRight.rotateAngleX = swingOpposite - attackWave * 1.9F - stagger * 0.3F;
                armRight.rotateAngleZ = 0.06F + MathHelper.sin(ageInTicks * 0.09F) * 0.03F;
            }
            if (armLeft != null) {
                armLeft.rotateAngleX = swing - attackWave * 0.5F;
                armLeft.rotateAngleZ = -0.06F - MathHelper.sin(ageInTicks * 0.09F) * 0.03F;
            }
            if (jaw != null) {
                jaw.rotateAngleX = 0.12F + Math.max(0.0F, attackWave) * 0.85F
                    + MathHelper.sin(ageInTicks * 0.21F) * 0.05F;
            }
            if (tail != null) {
                tail.rotateAngleY = MathHelper.sin(ageInTicks * 0.23F) * 0.28F
                    + MathHelper.cos(limbSwing * 0.6662F) * 0.10F * limbSwingAmount;
            }
            if (wingLeft != null && wingRight != null) {
                float flap = MathHelper.sin(ageInTicks * 0.42F) * 0.55F;
                wingLeft.rotateAngleZ = -0.25F - flap;
                wingRight.rotateAngleZ = 0.25F + flap;
            }

            // Glow-pass details follow the parts they are attached to.
            glowRoot.rotateAngleX = root.rotateAngleX;
            glowRoot.rotateAngleY = root.rotateAngleY;
            glowRoot.rotateAngleZ = root.rotateAngleZ;
            glowRoot.rotationPointX = root.rotationPointX;
            glowRoot.rotationPointY = root.rotationPointY;
            glowRoot.rotationPointZ = root.rotationPointZ;
            for (Attached attachment : attached) {
                attachment.part.rotateAngleX = attachment.parent.rotateAngleX;
                attachment.part.rotateAngleY = attachment.parent.rotateAngleY;
                attachment.part.rotateAngleZ = attachment.parent.rotateAngleZ;
            }
        }

        @Override
        public void render(MatrixStack matrices, IVertexBuilder buffer, int packedLight,
                           int packedOverlay, float red, float green, float blue, float alpha) {
            root.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            if (hasGlow) {
                glowRoot.render(matrices, buffer, GLOW_LIGHT, packedOverlay, red, green, blue, alpha);
            }
        }
    }
}
