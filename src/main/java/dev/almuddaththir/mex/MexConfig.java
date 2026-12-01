package dev.almuddaththir.mex;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * MEX configuration.
 *
 * <p>Split into two files by convention: {@code mex-common.toml} (server/gameplay, must
 * match on both sides) and {@code mex-client.toml} (particles, previews, UI). Every
 * performance-relevant toggle is exposed so low-end machines can dial effects down
 * without losing gameplay.</p>
 */
public final class MexConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ForgeConfigSpec.Builder common = new ForgeConfigSpec.Builder();
        COMMON = new Common(common);
        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        CLIENT = new Client(client);
        CLIENT_SPEC = client.build();
    }

    public static final class Common {
        public final ForgeConfigSpec.BooleanValue generateOre;
        public final ForgeConfigSpec.BooleanValue generateDungeons;
        public final ForgeConfigSpec.BooleanValue spawnCreatures;
        public final ForgeConfigSpec.IntValue creatureSpawnWeight;
        public final ForgeConfigSpec.BooleanValue bossesEnabled;
        public final ForgeConfigSpec.BooleanValue weaponDurability;
        public final ForgeConfigSpec.DoubleValue weaponDamageScale;
        public final ForgeConfigSpec.BooleanValue lungeEnabled;
        public final ForgeConfigSpec.IntValue maxSummonsPerCreature;
        public final ForgeConfigSpec.BooleanValue vaultlingProtectItems;
        public final ForgeConfigSpec.BooleanValue energyIntegration;
        public final ForgeConfigSpec.IntValue energyCapacity;
        public final ForgeConfigSpec.IntValue energyPerTick;
        public final ForgeConfigSpec.DoubleValue particleDensity;

        Common(ForgeConfigSpec.Builder builder) {
            builder.comment("World generation and spawning. Additive by default.")
                .push("world");
            generateOre = builder.comment("Generate copper and tin ore.")
                .define("generateOre", true);
            generateDungeons = builder.comment("Generate MEX dungeon sites.")
                .define("generateDungeons", true);
            spawnCreatures = builder.comment("Allow MEX creatures to spawn naturally.")
                .define("spawnCreatures", true);
            creatureSpawnWeight = builder.comment("Multiplier applied to MEX spawn weights (0 disables).")
                .defineInRange("creatureSpawnWeight", 1, 0, 10);
            bossesEnabled = builder.comment("Allow bosses to be spawned by dungeons.")
                .define("bossesEnabled", true);
            builder.pop();

            builder.comment("Combat tuning.").push("combat");
            weaponDurability = builder.comment("Weapons take durability damage on use.")
                .define("weaponDurability", true);
            weaponDamageScale = builder.comment("Global multiplier for MEX weapon damage.")
                .defineInRange("weaponDamageScale", 1.0D, 0.1D, 10.0D);
            lungeEnabled = builder.comment("Enable Lunge propulsion.")
                .define("lungeEnabled", true);
            builder.pop();

            builder.comment("Machine and companion balance.").push("systems");
            maxSummonsPerCreature = builder.comment("Maximum simultaneous summons per summoner.")
                .defineInRange("maxSummonsPerCreature", 6, 0, 32);
            vaultlingProtectItems = builder.comment("Protect marked items in the Vaultling.")
                .define("vaultlingProtectItems", true);
            energyIntegration = builder.comment(
                    "Let machines run from Forge Energy (FE / RF) through the standard "
                    + "IEnergyStorage capability. Cables, generators and storage cells from "
                    + "other mods can power MEX machines; solid fuel keeps working either way.")
                .define("energyIntegration", true);
            energyCapacity = builder.comment("FE buffer size per machine.")
                .defineInRange("energyCapacity", 10000, 0, 1000000);
            energyPerTick = builder.comment("FE consumed per tick while a machine works on cable power.")
                .defineInRange("energyPerTick", 20, 1, 1000);
            builder.pop();

            builder.comment("Visual effects. Gameplay information never depends on these.").push("effects");
            particleDensity = builder.comment(
                    "Density multiplier for MEX gameplay particles: weapon strikes, boss abilities "
                    + "and machine smoke. 0 disables all of them, which is the recommended "
                    + "setting for very weak integrated GPUs.")
                .defineInRange("particleDensity", 0.6D, 0.0D, 2.0D);
            builder.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue particles;
        public final ForgeConfigSpec.BooleanValue weaponTrails;
        public final ForgeConfigSpec.BooleanValue animatedPreview;
        public final ForgeConfigSpec.IntValue previewRefreshTicks;
        public final ForgeConfigSpec.BooleanValue bossBars;

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Client-side effects. All optional; disabling them only removes visuals.")
                .push("effects");
            particles = builder.comment("Spawn MEX particles (forge sparks, rune glows).")
                .define("particles", true);
            weaponTrails = builder.comment("Show swing trails on MEX weapons.")
                .define("weaponTrails", true);
            animatedPreview = builder.comment("Rotate the Assembly Station preview.")
                .define("animatedPreview", true);
            previewRefreshTicks = builder.comment("Preview refresh interval in ticks (higher = cheaper).")
                .defineInRange("previewRefreshTicks", 2, 1, 40);
            bossBars = builder.comment("Show MEX boss bars.")
                .define("bossBars", true);
            builder.pop();
        }
    }

    private MexConfig() {
    }
}
