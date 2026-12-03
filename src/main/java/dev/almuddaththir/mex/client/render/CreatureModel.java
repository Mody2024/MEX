package dev.almuddaththir.mex.client.render;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.util.math.vector.Vector3f;
import dev.almuddaththir.mex.entity.BossArchetypes;
import dev.almuddaththir.mex.entity.MexCreatureEntity;
import dev.almuddaththir.mex.entity.MobArchetype;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;

/**
 * Per-archetype creature rig with real skeletal animation.
 *
 * <p>The old renderer drew a single cube and recoloured it, so every creature in the mod was
 * the same silhouette. This model builds a genuine hierarchical skeleton per body family
 * (torso, head, jaw, arms, legs, wings, tails, spines, capes) and animates each joint from the
 * entity's own state: gait, head tracking, jaw opening, attack swings, hurt recoil, hovering
 * and a death collapse.</p>
 *
 * <p>All geometry is authored in absolute model space with the feet at {@code y = 24} and
 * 16 units per block, matching vanilla. {@link Rig#normalise()} then drops each rig exactly
 * onto the ground plane, so families of different authored heights still stand correctly.
 * Joints are attached with absolute pivots; only their offsets relative to the parent are
 * stored, which keeps rotation mathematically correct at every level.</p>
 */
public final class CreatureModel extends EntityModel<MexCreatureEntity> {
    private static final float GROUND = 24.0F;
    private static final int MAX_CACHED_RIGS = 64;

    private static final Map<String, Rig> CACHE = Collections.synchronizedMap(
        new LinkedHashMap<String, Rig>(16, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Rig> eldest) {
                return size() > MAX_CACHED_RIGS;
            }
        });

    private Rig rig;
    private String rigId = "";
    private boolean detailed = true;

    @Override
    public void setRotationAngles(MexCreatureEntity entity, float limbSwing, float limbSwingAmount,
                                  float ageInTicks, float netHeadYaw, float headPitch) {
        MobArchetype archetype = entity.getArchetype();
        String id = archetype == null ? "unknown" : archetype.id;
        if (!id.equals(rigId)) {
            rigId = id;
            Rig cached = CACHE.get(id);
            if (cached == null) {
                cached = new Rig(archetype, BossArchetypes.isBoss(id));
                CACHE.put(id, cached);
            }
            rig = cached;
        }
        if (rig == null) {
            return;
        }
        ClientPlayerEntity player = Minecraft.getInstance().player;
        detailed = BossArchetypes.isBoss(id) || player == null
            || entity.getDistanceSq(player) <= 28.0D * 28.0D;
        rig.animate(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch,
            detailed);
    }

    @Override
    public void render(MatrixStack matrices, IVertexBuilder buffer, int packedLight,
                       int packedOverlay, float red, float green, float blue, float alpha) {
        if (rig != null) {
            rig.render(matrices, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                detailed);
        }
    }

    // ------------------------------------------------------------------ rig

    /** A built rig: one skeleton, its palette and its family-specific animation. */
    static final class Rig {
        final String family;
        final boolean hovering;
        final float[] primary = new float[3];
        final float[] accent = new float[3];
        final Part root = new Part(0.0F, 0.0F, 0.0F);
        private final List<Part> parts = new ArrayList<>();

        Part body;
        Part head;
        Part jaw;
        Part armLeft;
        Part armRight;
        Part legLeft;
        Part legRight;
        Part legBackLeft;
        Part legBackRight;
        Part tail;
        Part wingLeft;
        Part wingRight;
        Part cape;
        Part crest;
        Part halo;
        final List<Part> spines = new ArrayList<>();
        final List<Part> ornaments = new ArrayList<>();
        float lift;
        float hover;

        Rig(MobArchetype archetype, boolean boss) {
            String shape = archetype == null ? "humanoid" : archetype.bodyShape;
            this.family = shape == null ? "humanoid" : shape.toLowerCase(Locale.ROOT);
            this.hovering = "wraith".equals(family) || "manta".equals(family);
            int p = archetype == null ? 0x8A8F7A : archetype.primaryColor;
            int a = archetype == null ? 0x4B5044 : archetype.accentColor;
            primary[0] = ((p >> 16) & 0xFF) / 255.0F;
            primary[1] = ((p >> 8) & 0xFF) / 255.0F;
            primary[2] = (p & 0xFF) / 255.0F;
            accent[0] = ((a >> 16) & 0xFF) / 255.0F;
            accent[1] = ((a >> 8) & 0xFF) / 255.0F;
            accent[2] = (a & 0xFF) / 255.0F;
            switch (family) {
                case "quad": buildQuad(boss); break;
                case "beast": buildBeast(boss); break;
                case "brute": buildBrute(boss); break;
                case "wraith": buildWraith(boss); break;
                case "blob": buildBlob(boss); break;
                case "maw": buildMaw(boss); break;
                case "manta": buildManta(boss); break;
                case "tall": buildTall(boss); break;
                default: buildHumanoid(boss); break;
            }
            normalise();
        }

        // -------------------------------------------------------- construction

        /** Declares a joint at an absolute pivot in model space. */
        Part node(float x, float y, float z) {
            Part part = new Part(x, y, z);
            parts.add(part);
            return part;
        }

        /** Attaches a joint to a parent, giving its absolute pivot. */
        void attach(Part parent, Part child, float absX, float absY, float absZ) {
            child.attachTo(parent, absX, absY, absZ);
        }

        void box(Part part, float x, float y, float z, float w, float h, float d) {
            part.addBox(x, y, z, w, h, d, null, 1.0F);
        }

        void box(Part part, float x, float y, float z, float w, float h, float d, float[] colour) {
            part.addBox(x, y, z, w, h, d, colour, 1.0F);
        }

        void box(Part part, float x, float y, float z, float w, float h, float d,
                 float[] colour, float tint) {
            part.addBox(x, y, z, w, h, d, colour, tint);
        }

        /** Drops the rig onto the ground plane and lets hovers sit slightly above it. */
        void normalise() {
            float lowest = Float.NEGATIVE_INFINITY;
            for (Part part : parts) {
                lowest = Math.max(lowest, part.maxY());
            }
            lift = lowest == Float.NEGATIVE_INFINITY ? 0.0F : GROUND - lowest;
            hover = hovering ? 2.0F : 0.0F;
        }

        // -------------------------------------------------------- families

        /** Armoured biped: legs, plated torso, helmet with crest, shoulder pauldrons. */
        void buildHumanoid(boolean boss) {
            float b = boss ? 1.12F : 1.0F;

            legLeft = node(-2.2F, 12.0F, 0.0F);
            box(legLeft, -4.2F, 12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
            box(legLeft, -4.4F, 20.5F, -2.4F, 4.4F, 3.5F, 4.8F, accent);
            legRight = node(2.2F, 12.0F, 0.0F);
            box(legRight, -0.2F, 12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
            box(legRight, -0.4F, 20.5F, -2.4F, 4.4F, 3.5F, 4.8F, accent);

            body = node(0.0F, 12.0F, 0.0F);
            box(body, -4.5F * b, 0.0F, -2.5F, 9.0F * b, 12.0F, 5.0F);
            box(body, -5.2F * b, 2.0F, -3.4F, 10.4F * b, 6.5F, 1.8F, accent);
            box(body, -4.8F * b, 3.0F, -2.6F, 9.6F * b, 1.2F, 5.4F, accent, 0.8F);

            head = node(0.0F, 12.0F, 0.0F);
            attach(body, head, 0.0F, 0.0F, 0.0F);
            box(head, -3.6F, -7.6F, -3.4F, 7.2F, 7.6F, 6.8F);
            box(head, -3.9F, -4.4F, -3.9F, 7.8F, 2.0F, 7.4F, accent, 0.85F);

            crest = node(0.0F, 0.0F, 0.0F);
            attach(head, crest, 0.0F, 0.0F, 0.0F);
            box(crest, -0.9F, -10.2F, -1.0F, 1.8F, 3.0F, 2.0F, accent);
            box(crest, -0.5F, -11.0F, -3.4F, 1.0F, 1.0F, 4.4F, accent, 1.15F);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, 0.0F, 0.0F);
            box(jaw, -2.4F, -1.2F, -4.2F, 4.8F, 2.4F, 2.0F, accent, 0.9F);

            armLeft = node(-5.6F * b, 3.0F, 0.0F);
            box(armLeft, -2.4F, 3.0F, -2.0F, 3.4F, 11.0F, 4.0F);
            box(armLeft, -3.2F, 2.0F, -2.8F, 5.4F, 3.4F, 5.6F, accent);
            box(armLeft, -2.6F, 12.4F, -2.2F, 3.8F, 2.4F, 4.4F, accent, 0.8F);
            armRight = node(5.6F * b, 3.0F, 0.0F);
            box(armRight, -1.0F, 3.0F, -2.0F, 3.4F, 11.0F, 4.0F);
            box(armRight, -2.2F, 2.0F, -2.8F, 5.4F, 3.4F, 5.6F, accent);
            box(armRight, -1.2F, 12.4F, -2.2F, 3.8F, 2.4F, 4.4F, accent, 0.8F);

            if (boss) {
                cape = node(0.0F, 1.0F, 2.6F);
                attach(body, cape, 0.0F, 1.0F, 2.6F);
                box(cape, -6.5F, 1.0F, 2.4F, 13.0F, 17.0F, 1.4F, accent, 0.75F);
            }
        }

        /** Four-legged hound: horizontal spine, long muzzle, four jointed legs, ridge spines. */
        void buildQuad(boolean boss) {
            float len = boss ? 15.0F : 12.0F;

            legLeft = node(-3.0F, 15.0F, -len / 2.0F + 1.6F);
            box(legLeft, -4.4F, 15.0F, -len / 2.0F, 2.8F, 9.0F, 2.8F);
            box(legLeft, -4.6F, 21.0F, -len / 2.0F - 0.3F, 3.2F, 3.0F, 3.6F, accent);
            legRight = node(3.0F, 15.0F, -len / 2.0F + 1.6F);
            box(legRight, 1.6F, 15.0F, -len / 2.0F, 2.8F, 9.0F, 2.8F);
            box(legRight, 1.4F, 21.0F, -len / 2.0F - 0.3F, 3.2F, 3.0F, 3.6F, accent);
            legBackLeft = node(-3.0F, 15.0F, len / 2.0F - 1.6F);
            box(legBackLeft, -4.4F, 15.0F, len / 2.0F - 2.8F, 2.8F, 9.0F, 2.8F);
            box(legBackLeft, -4.6F, 21.0F, len / 2.0F - 3.1F, 3.2F, 3.0F, 3.6F, accent);
            legBackRight = node(3.0F, 15.0F, len / 2.0F - 1.6F);
            box(legBackRight, 1.6F, 15.0F, len / 2.0F - 2.8F, 2.8F, 9.0F, 2.8F);
            box(legBackRight, 1.4F, 21.0F, len / 2.0F - 3.1F, 3.2F, 3.0F, 3.6F, accent);

            body = node(0.0F, 9.0F, 0.0F);
            box(body, -4.0F, 9.0F, -len / 2.0F, 8.0F, 6.5F, len);
            box(body, -4.6F, 10.0F, -len / 2.0F + 1.0F, 9.2F, 4.5F, 3.0F, accent);

            head = node(0.0F, 10.5F, -len / 2.0F);
            attach(body, head, 0.0F, 10.5F, -len / 2.0F);
            box(head, -3.4F, 4.5F, -len / 2.0F - 6.0F, 6.8F, 6.2F, 6.0F);
            box(head, -2.4F, 5.5F, -len / 2.0F - 8.4F, 4.8F, 4.0F, 2.8F);
            box(head, -0.7F, 3.0F, -len / 2.0F - 6.2F, 1.4F, 1.4F, 2.4F, accent);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, 10.5F, -len / 2.0F);
            box(jaw, -2.4F, 10.0F, -len / 2.0F - 8.6F, 4.8F, 2.2F, 3.4F, accent, 0.9F);

            tail = node(0.0F, 10.0F, len / 2.0F);
            attach(body, tail, 0.0F, 10.0F, len / 2.0F);
            box(tail, -1.2F, 9.0F, len / 2.0F, 2.4F, 2.4F, 8.0F, accent);

            for (int i = 0; i < 3; i++) {
                Part spine = node(0.0F, 9.0F, 0.0F);
                attach(body, spine, 0.0F, 9.0F, -4.0F + i * 3.5F);
                box(spine, -0.7F, 6.0F, -4.6F + i * 3.5F, 1.4F, 3.2F, 1.4F, accent);
                spines.add(spine);
            }
        }

        /** Heavy predator: low stance, tusked muzzle, broad chest, thick lashing tail. */
        void buildBeast(boolean boss) {
            legLeft = node(-4.2F, 14.0F, -4.8F);
            box(legLeft, -5.8F, 14.0F, -6.4F, 3.2F, 10.0F, 3.2F);
            legRight = node(4.2F, 14.0F, -4.8F);
            box(legRight, 2.6F, 14.0F, -6.4F, 3.2F, 10.0F, 3.2F);
            legBackLeft = node(-4.2F, 14.0F, 5.0F);
            box(legBackLeft, -5.8F, 14.0F, 3.4F, 3.2F, 10.0F, 3.2F);
            legBackRight = node(4.2F, 14.0F, 5.0F);
            box(legBackRight, 2.6F, 14.0F, 3.4F, 3.2F, 10.0F, 3.2F);

            body = node(0.0F, 7.0F, 0.0F);
            box(body, -5.5F, 7.0F, -7.0F, 11.0F, 8.0F, 14.0F);
            box(body, -6.0F, 9.0F, -8.0F, 12.0F, 5.5F, 3.4F, accent);

            head = node(0.0F, 10.0F, -7.5F);
            attach(body, head, 0.0F, 10.0F, -7.5F);
            box(head, -4.2F, 4.0F, -12.0F, 8.4F, 7.4F, 5.4F);
            box(head, -2.8F, 5.0F, -14.6F, 5.6F, 4.6F, 2.8F);
            Part tuskLeft = node(0.0F, 0.0F, 0.0F);
            attach(head, tuskLeft, -3.0F, 9.0F, -12.4F);
            box(tuskLeft, -3.6F, 6.0F, -16.0F, 1.4F, 1.4F, 4.2F, accent, 1.2F);
            Part tuskRight = node(0.0F, 0.0F, 0.0F);
            attach(head, tuskRight, 3.0F, 9.0F, -12.4F);
            box(tuskRight, 2.2F, 6.0F, -16.0F, 1.4F, 1.4F, 4.2F, accent, 1.2F);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, 10.5F, -12.0F);
            box(jaw, -3.2F, 10.5F, -14.6F, 6.4F, 3.0F, 4.6F, accent, 0.9F);

            tail = node(0.0F, 8.0F, 7.0F);
            attach(body, tail, 0.0F, 8.0F, 7.0F);
            box(tail, -1.5F, 7.0F, 7.0F, 3.0F, 3.0F, 9.0F, accent);

            for (int i = 0; i < 4; i++) {
                Part spine = node(0.0F, 0.0F, 0.0F);
                attach(body, spine, 0.0F, 7.0F, -5.0F + i * 3.0F);
                box(spine, -0.9F, 3.6F, -5.9F + i * 3.0F, 1.8F, 3.6F, 1.8F, accent);
                spines.add(spine);
            }
        }

        /** Armoured giant: broad torso, enormous arms, small head, slow stomping gait. */
        void buildBrute(boolean boss) {
            float b = boss ? 1.18F : 1.0F;

            legLeft = node(-3.6F, 16.0F, 0.0F);
            box(legLeft, -5.8F, 16.0F, -2.2F, 4.4F, 8.0F, 4.4F);
            box(legLeft, -6.2F, 21.0F, -2.6F, 5.2F, 3.0F, 5.2F, accent);
            legRight = node(3.6F, 16.0F, 0.0F);
            box(legRight, 1.4F, 16.0F, -2.2F, 4.4F, 8.0F, 4.4F);
            box(legRight, 1.0F, 21.0F, -2.6F, 5.2F, 3.0F, 5.2F, accent);

            body = node(0.0F, 5.0F, 0.0F);
            box(body, -7.0F * b, 5.0F, -4.0F, 14.0F * b, 11.0F, 8.0F);
            box(body, -8.0F * b, 7.0F, -5.2F, 16.0F * b, 7.0F, 2.6F, accent);
            box(body, -6.4F * b, 14.0F, -3.4F, 12.8F * b, 3.0F, 6.8F, accent, 0.8F);

            head = node(0.0F, 5.0F, 0.0F);
            attach(body, head, 0.0F, 5.0F, 0.0F);
            box(head, -3.6F, -2.0F, -3.4F, 7.2F, 6.4F, 6.8F);
            box(head, -3.9F, 1.0F, -3.9F, 7.8F, 1.8F, 7.4F, accent, 0.9F);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, 2.4F, -3.0F);
            box(jaw, -2.8F, 2.4F, -4.6F, 5.6F, 2.6F, 2.6F, accent, 0.85F);

            armLeft = node(-9.0F * b, 7.0F, 0.0F);
            box(armLeft, -11.4F, 7.0F, -2.4F, 4.8F, 12.0F, 4.8F);
            box(armLeft, -12.0F, 6.0F, -3.0F, 6.0F, 4.0F, 6.0F, accent);
            box(armLeft, -11.6F, 17.0F, -2.8F, 5.2F, 3.4F, 5.6F, accent, 0.8F);
            armRight = node(9.0F * b, 7.0F, 0.0F);
            box(armRight, 6.6F, 7.0F, -2.4F, 4.8F, 12.0F, 4.8F);
            box(armRight, 6.0F, 6.0F, -3.0F, 6.0F, 4.0F, 6.0F, accent);
            box(armRight, 6.4F, 17.0F, -2.8F, 5.2F, 3.4F, 5.6F, accent, 0.8F);

            for (int i = 0; i < 3; i++) {
                Part spine = node(0.0F, 0.0F, 0.0F);
                attach(body, spine, 0.0F, 5.0F, -3.0F + i * 3.0F);
                box(spine, -1.1F, 0.6F, -3.9F + i * 3.0F, 2.2F, 4.4F, 2.2F, accent, 1.1F);
                spines.add(spine);
            }
            if (boss) {
                halo = node(0.0F, 0.0F, 0.0F);
                attach(body, halo, 0.0F, 2.0F, 0.0F);
                box(halo, -7.0F, 2.0F, -7.0F, 14.0F, 1.6F, 14.0F, accent, 1.3F);
            }
        }

        /** Hovering spirit: billowing robe, wide hood, floating sleeves, no legs. */
        void buildWraith(boolean boss) {
            body = node(0.0F, 2.0F, 0.0F);
            box(body, -4.5F, 2.0F, -3.0F, 9.0F, 14.0F, 6.0F);
            box(body, -5.2F, 6.0F, -4.0F, 10.4F, 7.0F, 1.8F, accent);
            box(body, -4.9F, 2.4F, -3.4F, 9.8F, 1.4F, 6.8F, accent, 0.8F);

            head = node(0.0F, 2.0F, 0.0F);
            attach(body, head, 0.0F, 2.0F, 0.0F);
            box(head, -3.8F, -5.0F, -3.8F, 7.6F, 7.0F, 7.6F);
            box(head, -4.8F, -7.6F, -4.8F, 9.6F, 4.0F, 9.6F, accent, 0.85F);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, -1.0F, -3.0F);
            box(jaw, -2.6F, -1.0F, -6.0F, 5.2F, 2.0F, 2.4F, accent, 0.9F);

            armLeft = node(-5.4F, 4.0F, 0.0F);
            box(armLeft, -6.8F, 4.0F, -1.4F, 2.8F, 9.0F, 2.8F, accent, 0.9F);
            armRight = node(5.4F, 4.0F, 0.0F);
            box(armRight, 4.0F, 4.0F, -1.4F, 2.8F, 9.0F, 2.8F, accent, 0.9F);

            for (int i = 0; i < 4; i++) {
                Part hem = node(0.0F, 0.0F, 0.0F);
                float x = -3.6F + i * 2.4F;
                attach(body, hem, x, 16.0F, 2.4F);
                box(hem, x - 1.2F, 12.0F, 1.8F, 2.4F, 9.0F, 1.6F, accent, 0.7F + i * 0.05F);
                ornaments.add(hem);
            }
            tail = node(0.0F, 0.0F, 0.0F);
            attach(body, tail, 0.0F, 6.0F, 3.0F);
            box(tail, -1.3F, 4.8F, 3.0F, 2.6F, 2.6F, 6.0F, accent, 1.1F);
        }

        /** Gelatinous blob: squat mass, orb eyes, front maw, squash-and-stretch. */
        void buildBlob(boolean boss) {
            body = node(0.0F, 12.0F, 0.0F);
            box(body, -6.5F, 12.0F, -6.5F, 13.0F, 9.0F, 13.0F);
            box(body, -4.6F, 14.0F, -4.6F, 9.2F, 5.5F, 9.2F, accent, 0.9F);
            box(body, -6.8F, 19.5F, -6.8F, 13.6F, 1.6F, 13.6F, accent, 0.7F);

            head = node(0.0F, 0.0F, 0.0F);
            attach(body, head, 0.0F, 12.0F, -1.0F);
            box(head, -2.8F, 8.4F, -3.8F, 5.6F, 4.6F, 5.6F, accent, 1.15F);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(body, jaw, 0.0F, 17.0F, -6.0F);
            box(jaw, -2.2F, 15.0F, -7.6F, 4.4F, 2.6F, 2.8F, accent, 0.8F);

            for (int i = 0; i < 3; i++) {
                double angle = Math.PI * 2.0D / 3.0D * i;
                float px = (float) (Math.cos(angle) * 7.0D);
                float pz = (float) (Math.sin(angle) * 7.0D);
                Part eye = node(px, 13.0F, pz);
                attach(body, eye, px, 13.0F, pz);
                box(eye, px - 1.2F, 11.9F, pz - 1.2F, 2.4F, 2.4F, 2.4F, accent, 1.3F);
                ornaments.add(eye);
            }
        }

        /** Gaping maw: opposed jaw halves with interlocking teeth and a barbed tail. */
        void buildMaw(boolean boss) {
            body = node(0.0F, 10.0F, 0.0F);
            box(body, -7.0F, 10.0F, -7.0F, 14.0F, 10.0F, 14.0F);
            box(body, -7.4F, 17.0F, -7.4F, 14.8F, 2.0F, 14.8F, accent, 0.8F);

            Part upper = node(0.0F, 0.0F, 0.0F);
            attach(body, upper, 0.0F, 10.0F, 0.0F);
            box(upper, -6.4F, 5.0F, -7.2F, 12.8F, 3.4F, 14.4F, accent, 1.1F);

            jaw = node(0.0F, 0.0F, 0.0F);
            attach(body, jaw, 0.0F, 13.0F, 0.0F);
            box(jaw, -5.8F, 13.0F, -6.4F, 11.6F, 4.4F, 12.8F, accent, 0.85F);

            for (int i = 0; i < 4; i++) {
                float z = -5.0F + i * 3.6F;
                Part top = node(0.0F, 0.0F, 0.0F);
                attach(upper, top, 0.0F, 8.0F, z);
                box(top, -1.0F, 6.0F, z - 1.0F, 2.0F, 2.6F, 2.0F, accent, 1.25F);
                ornaments.add(top);
                Part bottom = node(0.0F, 0.0F, 0.0F);
                attach(jaw, bottom, 0.0F, 13.0F, z);
                box(bottom, -1.0F, 13.0F, z - 1.0F, 2.0F, 2.6F, 2.0F, accent, 1.25F);
                ornaments.add(bottom);
            }
            tail = node(0.0F, 0.0F, 0.0F);
            attach(body, tail, 0.0F, 13.0F, 7.0F);
            box(tail, -1.6F, 11.4F, 7.0F, 3.2F, 3.2F, 8.0F, accent, 0.95F);
        }

        /** Void manta: flat body, two long flapping wings, whip tail. */
        void buildManta(boolean boss) {
            body = node(0.0F, 8.0F, 0.0F);
            box(body, -6.0F, 8.0F, -8.0F, 12.0F, 3.4F, 16.0F);
            box(body, -4.4F, 8.4F, -8.4F, 8.8F, 2.6F, 4.0F, accent, 1.1F);

            head = node(0.0F, 0.0F, 0.0F);
            attach(body, head, 0.0F, 9.0F, -8.0F);
            box(head, -4.6F, 7.4F, -14.0F, 9.2F, 3.6F, 6.4F);
            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, 10.6F, -13.0F);
            box(jaw, -3.2F, 10.2F, -14.6F, 6.4F, 1.8F, 2.6F, accent, 0.8F);

            wingLeft = node(-6.0F, 9.0F, 0.0F);
            box(wingLeft, -17.0F, 8.6F, -5.0F, 11.0F, 1.4F, 11.0F, accent, 0.9F);
            wingRight = node(6.0F, 9.0F, 0.0F);
            box(wingRight, 6.0F, 8.6F, -5.0F, 11.0F, 1.4F, 11.0F, accent, 0.9F);

            tail = node(0.0F, 0.0F, 0.0F);
            attach(body, tail, 0.0F, 9.0F, 8.0F);
            box(tail, -0.9F, 8.1F, 8.0F, 1.8F, 1.8F, 16.0F, accent, 1.05F);
        }

        /** Stilt-legged horror: long legs, narrow torso held high, long arms, spined back. */
        void buildTall(boolean boss) {
            legLeft = node(-1.4F, 8.0F, 0.0F);
            box(legLeft, -2.2F, 8.0F, -1.0F, 1.6F, 16.0F, 1.6F);
            box(legLeft, -2.6F, 21.0F, -1.4F, 2.4F, 3.0F, 2.4F, accent);
            legRight = node(1.4F, 8.0F, 0.0F);
            box(legRight, 0.6F, 8.0F, -1.0F, 1.6F, 16.0F, 1.6F);
            box(legRight, 0.2F, 21.0F, -1.4F, 2.4F, 3.0F, 2.4F, accent);

            body = node(0.0F, -6.0F, 0.0F);
            box(body, -3.2F, -6.0F, -2.6F, 6.4F, 14.0F, 5.2F);
            box(body, -3.8F, 0.0F, -3.4F, 7.6F, 6.0F, 1.8F, accent);

            head = node(0.0F, -6.0F, 0.0F);
            attach(body, head, 0.0F, -6.0F, 0.0F);
            box(head, -3.2F, -13.0F, -3.2F, 6.4F, 7.0F, 6.4F);
            box(head, -3.5F, -9.4F, -3.6F, 7.0F, 1.6F, 7.0F, accent, 0.9F);
            jaw = node(0.0F, 0.0F, 0.0F);
            attach(head, jaw, 0.0F, -7.0F, -3.0F);
            box(jaw, -2.2F, -7.0F, -4.4F, 4.4F, 2.0F, 2.2F, accent, 0.85F);

            armLeft = node(-4.0F, -3.0F, 0.0F);
            box(armLeft, -4.8F, -3.0F, -0.8F, 1.6F, 15.0F, 1.6F);
            armRight = node(4.0F, -3.0F, 0.0F);
            box(armRight, 3.2F, -3.0F, -0.8F, 1.6F, 15.0F, 1.6F);

            for (int i = 0; i < 4; i++) {
                Part spine = node(0.0F, 0.0F, 0.0F);
                attach(body, spine, 0.0F, -5.0F + i * 1.4F, 2.4F);
                box(spine, -0.6F, -9.0F + i * 1.4F, 2.4F, 1.2F, 4.0F, 1.2F, accent, 1.1F);
                spines.add(spine);
            }
        }

        // -------------------------------------------------------- animation

        void animate(MexCreatureEntity entity, float limbSwing, float limbSwingAmount,
                     float ageInTicks, float netHeadYaw, float headPitch, boolean detailed) {
            float walk = MathHelper.clamp(limbSwingAmount, 0.0F, 1.0F);
            float swing = limbSwing * 0.6662F;
            float yaw = netHeadYaw * 0.017453292F;
            float pitch = headPitch * 0.017453292F;
            float idle = MathHelper.sin(ageInTicks * 0.08F) * 0.02F;
            float hoverBob = hovering ? MathHelper.sin(ageInTicks * 0.11F) * 1.6F : 0.0F;
            float stepBob = hovering ? 0.0F : Math.abs(MathHelper.sin(swing)) * 1.1F * walk;

            root.setRelative(0.0F, lift + hover + hoverBob + stepBob, 0.0F);
            root.rotateAngleY = yaw * 0.3F;
            root.rotateAngleX = entity.hurtTime > 0
                ? MathHelper.sin(entity.hurtTime * 0.9F) * 0.12F : 0.0F;
            if (entity.deathTime > 0) {
                root.rotateAngleX = Math.min(1.4F, entity.deathTime * 0.1F);
            }
            root.rotateAngleZ = MathHelper.sin(swing * 0.5F) * 0.05F * walk;

            if (body != null) {
                body.rotateAngleX = 0.03F * walk + idle;
                body.rotateAngleZ = -MathHelper.sin(swing) * 0.04F * walk;
            }
            if (head != null) {
                head.rotateAngleY = yaw * 0.6F;
                head.rotateAngleX = pitch * 0.75F + idle;
                head.rotateAngleZ = MathHelper.sin(ageInTicks * 0.06F) * 0.05F;
            }
            if (jaw != null) {
                float open = 0.05F + MathHelper.sin(ageInTicks * 0.14F) * 0.04F;
                if (entity.swingProgress > 0.0F) {
                    open += MathHelper.sin(entity.swingProgress * (float) Math.PI) * 0.55F;
                }
                if (entity.getAttackTarget() != null) {
                    open += 0.16F;
                }
                jaw.rotateAngleX = open;
            }
            if (crest != null) {
                crest.rotateAngleX = -0.1F + MathHelper.sin(ageInTicks * 0.2F) * 0.07F;
            }
            if (legLeft != null) {
                legLeft.rotateAngleX = MathHelper.cos(swing) * 0.8F * walk;
            }
            if (legRight != null) {
                legRight.rotateAngleX = -MathHelper.cos(swing) * 0.8F * walk;
            }
            if (legBackLeft != null) {
                legBackLeft.rotateAngleX = -MathHelper.cos(swing) * 0.7F * walk;
            }
            if (legBackRight != null) {
                legBackRight.rotateAngleX = MathHelper.cos(swing) * 0.7F * walk;
            }
            if (armLeft != null) {
                armLeft.rotateAngleX = -MathHelper.cos(swing) * 0.65F * walk;
                armLeft.rotateAngleZ = 0.07F + MathHelper.sin(ageInTicks * 0.09F) * 0.04F;
            }
            if (armRight != null) {
                armRight.rotateAngleX = MathHelper.cos(swing) * 0.65F * walk;
                armRight.rotateAngleZ = -0.07F - MathHelper.sin(ageInTicks * 0.09F) * 0.04F;
                if (entity.swingProgress > 0.0F) {
                    float arc = MathHelper.sin(entity.swingProgress * (float) Math.PI);
                    armRight.rotateAngleX -= arc * 2.0F;
                    armRight.rotateAngleZ -= arc * 0.3F;
                }
            }
            if (wingLeft != null && wingRight != null) {
                float flap = MathHelper.sin(ageInTicks * 0.5F) * 0.55F + 0.15F * walk;
                wingLeft.rotateAngleZ = flap;
                wingRight.rotateAngleZ = -flap;
                wingLeft.rotateAngleY = MathHelper.cos(ageInTicks * 0.5F) * 0.12F;
                wingRight.rotateAngleY = -MathHelper.cos(ageInTicks * 0.5F) * 0.12F;
            }
            if (tail != null) {
                tail.rotateAngleY = MathHelper.sin(swing * 0.8F) * 0.3F * walk
                    + MathHelper.sin(ageInTicks * 0.1F) * 0.1F;
                tail.rotateAngleX = -0.18F + MathHelper.sin(ageInTicks * 0.17F) * 0.09F;
            }
            if (cape != null) {
                cape.rotateAngleX = 0.1F + MathHelper.sin(ageInTicks * 0.13F) * 0.08F + walk * 0.3F;
            }
            if (detailed) {
                for (int i = 0; i < spines.size(); i++) {
                    spines.get(i).rotateAngleX =
                        MathHelper.sin(ageInTicks * 0.12F + i * 0.7F) * 0.1F;
                }
                for (int i = 0; i < ornaments.size(); i++) {
                    ornaments.get(i).rotateAngleY = ageInTicks * 0.03F + i * 0.6F;
                }
                if (halo != null) {
                    halo.rotateAngleY = ageInTicks * 0.05F;
                }
            }
        }

        void render(MatrixStack matrices, IVertexBuilder buffer, int light, int overlay,
                    float red, float green, float blue, float alpha, boolean detailed) {
            root.render(matrices, buffer, light, overlay, red, green, blue, alpha, detailed);
        }
    }

    // ----------------------------------------------------------------- part

    /** One joint: geometry authored around an absolute pivot, plus its child joints. */
    static final class Part {
        final List<Part> children = new ArrayList<>();
        private ModelRenderer renderer;
        private float absX;
        private float absY;
        private float absZ;
        private float relX;
        private float relY;
        private float relZ;
        float rotateAngleX;
        float rotateAngleY;
        float rotateAngleZ;
        private float[] colour;
        private float tint = 1.0F;
        private float maxY = Float.NEGATIVE_INFINITY;

        Part(float absX, float absY, float absZ) {
            this.absX = absX;
            this.absY = absY;
            this.absZ = absZ;
            this.relX = absX;
            this.relY = absY;
            this.relZ = absZ;
        }

        void addBox(float x, float y, float z, float w, float h, float d, float[] colour,
                    float tint) {
            if (renderer == null) {
                renderer = new ModelRenderer(64, 64, 0, 0);
            }
            renderer.addBox(x - absX, y - absY, z - absZ, w, h, d, 0.0F);
            maxY = Math.max(maxY, y + h);
            this.colour = colour;
            this.tint = tint;
        }

        float maxY() {
            return maxY;
        }

        void attachTo(Part parent, float targetX, float targetY, float targetZ) {
            this.absX = targetX;
            this.absY = targetY;
            this.absZ = targetZ;
            this.relX = targetX - parent.absX;
            this.relY = targetY - parent.absY;
            this.relZ = targetZ - parent.absZ;
            parent.children.add(this);
        }

        /** Overrides the render-space offset; used by the root for ground lift and bobbing. */
        void setRelative(float x, float y, float z) {
            this.relX = x;
            this.relY = y;
            this.relZ = z;
        }

        void render(MatrixStack matrices, IVertexBuilder buffer, int light, int overlay,
                    float red, float green, float blue, float alpha, boolean detailed) {
            matrices.push();
            matrices.translate(relX / 16.0F, relY / 16.0F, relZ / 16.0F);
            if (rotateAngleZ != 0.0F) {
                matrices.rotate(Vector3f.ZP.rotation(rotateAngleZ));
            }
            if (rotateAngleY != 0.0F) {
                matrices.rotate(Vector3f.YP.rotation(rotateAngleY));
            }
            if (rotateAngleX != 0.0F) {
                matrices.rotate(Vector3f.XP.rotation(rotateAngleX));
            }
            if (renderer != null) {
                float cr = colour == null ? 1.0F : colour[0] * tint;
                float cg = colour == null ? 1.0F : colour[1] * tint;
                float cb = colour == null ? 1.0F : colour[2] * tint;
                renderer.render(matrices, buffer, light, overlay, cr * red, cg * green,
                    cb * blue, alpha);
            }
            if (detailed) {
                for (Part child : children) {
                    child.render(matrices, buffer, light, overlay, red, green, blue, alpha, true);
                }
            }
            matrices.pop();
        }
    }
}
