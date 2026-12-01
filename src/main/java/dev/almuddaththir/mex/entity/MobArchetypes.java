package dev.almuddaththir.mex.entity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The MEX creature roster: 30 distinct creatures with individual stats, drop tables,
 * silhouette recipes, and AI behaviour classes.
 */
public final class MobArchetypes {
    private static final Map<String, MobArchetype> ALL = new LinkedHashMap<>();

    private static void add(MobArchetype a) {
        ALL.put(a.id, a);
    }

    static {
        // ---- Undead / crypt line (Overworld, surface + caves) ----
        add(new MobArchetype("hollow_soldier", 20, 4, 0.26, 24, 0.6, 1.9, 8,
            MobArchetype.Behaviour.MELEE, "minecraft:bone", 1, 2, 0x8a8f7a, 0x4b5044, "humanoid"));
        add(new MobArchetype("crypt_archer", 16, 3, 0.25, 32, 0.6, 1.9, 9,
            MobArchetype.Behaviour.RANGED, "minecraft:arrow", 2, 5, 0x6f7360, 0x2f3328, "humanoid"));
        add(new MobArchetype("grave_knight", 42, 7, 0.23, 28, 0.75, 2.1, 22,
            MobArchetype.Behaviour.TANK, "minecraft:iron_ingot", 1, 2, 0x585d66, 0x22262c, "humanoid"));
        add(new MobArchetype("bone_reaver", 28, 6, 0.31, 26, 0.65, 2.0, 15,
            MobArchetype.Behaviour.MELEE, "minecraft:bone", 2, 4, 0x9a9c8c, 0x40412f, "humanoid"));
        add(new MobArchetype("rift_wraith", 24, 6, 0.30, 30, 0.6, 2.2, 24,
            MobArchetype.Behaviour.FLYER, "mex:flint_shard", 1, 3, 0x4a3d6b, 0x9a7bff, "wraith"));
        add(new MobArchetype("voidling", 18, 5, 0.32, 28, 0.55, 1.4, 20,
            MobArchetype.Behaviour.LEAPER, "minecraft:ender_pearl", 0, 1, 0x2b2140, 0x8f6dff, "blob"));
        add(new MobArchetype("end_stalker", 34, 8, 0.34, 36, 0.6, 2.6, 30,
            MobArchetype.Behaviour.LEAPER, "minecraft:ender_eye", 0, 1, 0x1d1428, 0xc46dff, "tall"));

        // ---- Ashen / Nether line ----
        add(new MobArchetype("ash_walker", 26, 5, 0.28, 26, 0.6, 1.9, 14,
            MobArchetype.Behaviour.MELEE, "mex:slag", 1, 3, 0x4a3a33, 0xff6a2a, "humanoid"));
        add(new MobArchetype("ashfiend", 46, 9, 0.30, 30, 0.8, 2.3, 32,
            MobArchetype.Behaviour.BERSERKER, "mex:slag", 2, 4, 0x5a2a20, 0xff3a1a, "beast"));
        add(new MobArchetype("obsidian_brute", 70, 11, 0.20, 26, 1.0, 2.6, 45,
            MobArchetype.Behaviour.TANK, "minecraft:obsidian", 2, 4, 0x1c1a24, 0x6c3aa8, "brute"));

        // ---- Mechanical / forge line ----
        add(new MobArchetype("iron_husk", 34, 6, 0.24, 26, 0.7, 2.0, 18,
            MobArchetype.Behaviour.TANK, "mex:steel_nugget", 1, 3, 0x7c828c, 0xd07840, "humanoid"));
        add(new MobArchetype("forge_sentinel", 60, 9, 0.22, 30, 0.9, 2.5, 40,
            MobArchetype.Behaviour.RANGED, "mex:steel_ingot", 1, 2, 0x6b717b, 0xff8a3a, "brute"));
        add(new MobArchetype("gear_hound", 22, 5, 0.38, 28, 0.8, 0.9, 12,
            MobArchetype.Behaviour.LEAPER, "mex:steel_nugget", 1, 2, 0x8a8f98, 0x50d8ff, "quad"));
        add(new MobArchetype("rust_golem", 55, 8, 0.21, 30, 1.1, 2.7, 34,
            MobArchetype.Behaviour.TANK, "minecraft:iron_ingot", 1, 3, 0x8a5a34, 0x4a2a18, "brute"));
        add(new MobArchetype("clockwork_archer", 20, 4, 0.26, 34, 0.6, 1.9, 16,
            MobArchetype.Behaviour.RANGED, "minecraft:arrow", 3, 6, 0x9a8a68, 0x60c0e0, "humanoid"));
        add(new MobArchetype("the_first_smith", 300, 16, 0.24, 40, 1.4, 3.2, 500,
            MobArchetype.Behaviour.SUMMONER, "mex:steel_ingot", 4, 8, 0x3a3f48, 0xffb040, "brute"));

        // ---- Cave line ----
        add(new MobArchetype("tunnel_stalker", 30, 7, 0.30, 30, 0.8, 1.8, 20,
            MobArchetype.Behaviour.BURROWER, "mex:flint_shard", 1, 3, 0x3a3f3a, 0x8a6a48, "quad"));
        add(new MobArchetype("burrower", 24, 5, 0.27, 26, 0.7, 1.0, 14,
            MobArchetype.Behaviour.BURROWER, "minecraft:stone", 1, 3, 0x6a5a44, 0x3a2e22, "quad"));
        add(new MobArchetype("cave_leaper", 20, 6, 0.40, 26, 0.6, 0.8, 12,
            MobArchetype.Behaviour.LEAPER, "minecraft:spider_eye", 0, 2, 0x4a5a3a, 0xaad04a, "blob"));
        add(new MobArchetype("crystal_crawler", 26, 5, 0.29, 28, 0.9, 0.7, 18,
            MobArchetype.Behaviour.MELEE, "minecraft:amethyst_shard", 1, 3, 0x6a5aa0, 0xffd0ff, "quad"));
        add(new MobArchetype("deep_maw", 80, 12, 0.19, 30, 1.4, 1.6, 52,
            MobArchetype.Behaviour.TANK, "mex:flint_shard", 3, 6, 0x2a1e28, 0xff3a5a, "maw"));

        // ---- Wild line ----
        add(new MobArchetype("blight_wolf", 24, 5, 0.36, 30, 0.8, 1.0, 12,
            MobArchetype.Behaviour.LEAPER, "minecraft:bone", 1, 2, 0x4a5a3a, 0x9ac040, "quad"));
        add(new MobArchetype("thorn_beast", 40, 7, 0.25, 28, 1.0, 1.6, 24,
            MobArchetype.Behaviour.MELEE, "minecraft:oak_sapling", 1, 3, 0x3a5a2a, 0xd0e060, "beast"));
        add(new MobArchetype("corrupted_treant", 65, 9, 0.18, 26, 1.2, 2.8, 38,
            MobArchetype.Behaviour.SUMMONER, "minecraft:oak_log", 2, 4, 0x2f4a26, 0x6a4a8a, "brute"));

        // ---- Bandit line ----
        add(new MobArchetype("bandit", 22, 5, 0.29, 28, 0.6, 1.9, 10,
            MobArchetype.Behaviour.MELEE, "mex:copper_nugget", 1, 3, 0x6a5a4a, 0xc0a060, "humanoid"));
        add(new MobArchetype("relic_hunter", 26, 6, 0.30, 32, 0.6, 1.9, 14,
            MobArchetype.Behaviour.RANGED, "mex:copper_nugget", 1, 4, 0x4a4a5a, 0xd0c060, "humanoid"));
        add(new MobArchetype("mercenary", 34, 7, 0.28, 30, 0.65, 2.0, 20,
            MobArchetype.Behaviour.MELEE, "mex:steel_nugget", 1, 3, 0x5a5a68, 0xe05050, "humanoid"));
        add(new MobArchetype("outlaw_captain", 48, 9, 0.27, 34, 0.75, 2.1, 32,
            MobArchetype.Behaviour.SUMMONER, "mex:steel_nugget", 2, 5, 0x4a3a3a, 0xffd040, "humanoid"));
        add(new MobArchetype("cultist", 24, 6, 0.26, 30, 0.6, 1.9, 18,
            MobArchetype.Behaviour.RANGED, "minecraft:ender_pearl", 0, 1, 0x3a2a4a, 0xb060ff, "humanoid"));

        // ---- Void / End line ----
        add(new MobArchetype("void_manta", 40, 8, 0.32, 36, 1.6, 0.8, 34,
            MobArchetype.Behaviour.FLYER, "minecraft:phantom_membrane", 1, 3, 0x201a34, 0x7a5aff, "manta"));

        // ---- Bosses (also plain archetypes; phases are handled by BossEntity) ----
        add(new MobArchetype("ironbound_warden", 220, 13, 0.23, 36, 1.3, 2.9, 200,
            MobArchetype.Behaviour.TANK, "mex:steel_ingot", 3, 6, 0x5a6068, 0xff7a20, "brute"));
        add(new MobArchetype("hollow_king", 260, 14, 0.24, 36, 1.2, 3.0, 240,
            MobArchetype.Behaviour.SUMMONER, "minecraft:bone", 6, 10, 0x8a8a72, 0x3a3a2a, "humanoid"));
        add(new MobArchetype("broodmother", 240, 12, 0.26, 34, 1.6, 1.6, 220,
            MobArchetype.Behaviour.SUMMONER, "minecraft:spider_eye", 4, 8, 0x3a2a2a, 0xa04a2a, "maw"));
        add(new MobArchetype("astral_engine", 280, 15, 0.22, 40, 1.5, 2.2, 260,
            MobArchetype.Behaviour.RANGED, "mex:steel_ingot", 4, 7, 0x2a3a4a, 0x40e0ff, "brute"));
        add(new MobArchetype("rootbound", 300, 14, 0.20, 34, 1.8, 3.4, 280,
            MobArchetype.Behaviour.SUMMONER, "minecraft:oak_log", 8, 14, 0x24381e, 0x8ad040, "brute"));
        add(new MobArchetype("ashen_tyrant", 320, 17, 0.24, 38, 1.6, 3.2, 300,
            MobArchetype.Behaviour.BERSERKER, "mex:slag", 6, 10, 0x3a1a14, 0xff4a10, "brute"));
        add(new MobArchetype("crystal_devourer", 340, 16, 0.23, 38, 1.7, 2.6, 320,
            MobArchetype.Behaviour.TANK, "minecraft:amethyst_shard", 8, 12, 0x4a3a7a, 0xffc0ff, "maw"));
        add(new MobArchetype("drowned_sovereign", 360, 18, 0.25, 40, 1.2, 3.0, 340,
            MobArchetype.Behaviour.RANGED, "minecraft:prismarine_shard", 6, 10, 0x1a3a4a, 0x40e0c0, "humanoid"));
        add(new MobArchetype("rift_monarch", 420, 20, 0.27, 44, 1.3, 3.4, 400,
            MobArchetype.Behaviour.SUMMONER, "minecraft:ender_eye", 2, 4, 0x1a1028, 0xc060ff, "tall"));
        add(new MobArchetype("rift_guardian", 380, 18, 0.24, 40, 1.8, 3.0, 360,
            MobArchetype.Behaviour.TANK, "minecraft:obsidian", 6, 10, 0x140f1e, 0x8040ff, "brute"));
    }

    public static MobArchetype get(String id) {
        return ALL.get(id);
    }

    public static List<MobArchetype> all() {
        return new ArrayList<>(ALL.values());
    }

    public static List<MobArchetype> creatures() {
        List<MobArchetype> out = new ArrayList<>();
        for (MobArchetype a : ALL.values()) {
            if (!BossArchetypes.isBoss(a.id)) {
                out.add(a);
            }
        }
        return out;
    }

    public static List<MobArchetype> bosses() {
        List<MobArchetype> out = new ArrayList<>();
        for (MobArchetype a : ALL.values()) {
            if (BossArchetypes.isBoss(a.id)) {
                out.add(a);
            }
        }
        return out;
    }

    private MobArchetypes() {
    }
}
