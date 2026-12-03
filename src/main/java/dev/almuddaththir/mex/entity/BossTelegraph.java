package dev.almuddaththir.mex.entity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The wind-up before every boss ability: how long it takes, what it warns with, and how far
 * the warning is visible.
 *
 * <p>Before this, every boss mechanic fired on a silent 60-tick timer. A player had no way to
 * know a shockwave was coming, so the fight was decided by the tick the player happened to be
 * near the boss rather than by their reaction. Each ability now announces itself with the
 * particle language the dungeon theme uses, holds for a readable wind-up, and only then
 * resolves.</p>
 *
 * <p>The table lives in plain Java on purpose: {@code LogicChecks} verifies that every boss in
 * {@link BossArchetypes} has a telegraph for every phase, that wind-ups are long enough to
 * react to, and that no later phase is silent.</p>
 */
public final class BossTelegraph {
    /** One ability's wind-up profile. */
    public static final class Profile {
        public final String id;
        /** Ticks of warning before the ability resolves (20 = 1s). */
        public final int windupTicks;
        /** Cooldown after the ability resolves, in ticks. */
        public final int cooldownTicks;
        /** Particle used for the warning, by vanilla registry name. */
        public final String particle;
        /** How far the warning is sent, in blocks. */
        public final double radius;
        /** Sound played at the start of the wind-up, by vanilla registry name. */
        public final String sound;

        Profile(String id, int windupTicks, int cooldownTicks, String particle, double radius,
                String sound) {
            this.id = id;
            this.windupTicks = windupTicks;
            this.cooldownTicks = cooldownTicks;
            this.particle = particle;
            this.radius = radius;
            this.sound = sound;
        }

        public boolean isReadable() {
            // 15 ticks (0.75s) is the floor for a warning a player can actually answer.
            return windupTicks >= 15 && cooldownTicks > windupTicks;
        }
    }

    private static final Map<String, Profile> ABILITIES = new LinkedHashMap<>();

    static {
        Profile slam = new Profile("slam", 20, 80, "block", 6.0D, "block.anvil.land");
        Profile shockwave = new Profile("shockwave", 30, 100, "explosion", 8.0D, "entity.generic.explode");
        Profile summon = new Profile("summon", 24, 120, "smoke", 6.0D, "entity.evoker.prepare_summon");
        Profile beam = new Profile("beam", 36, 110, "end_rod", 14.0D, "block.beacon.activate");
        Profile roots = new Profile("roots", 25, 90, "composter", 7.0D, "block.grass.break");
        Profile heal = new Profile("heal", 30, 160, "heart", 6.0D, "block.brewing_stand.brew");
        Profile fire = new Profile("fire", 22, 90, "flame", 7.0D, "item.firecharge.use");
        Profile shards = new Profile("shards", 26, 95, "crit", 7.0D, "block.glass.break");
        Profile whirlpool = new Profile("whirlpool", 32, 120, "bubble", 9.0D, "entity.dolphin.splash");
        Profile rift = new Profile("rift", 28, 110, "portal", 10.0D, "block.portal.trigger");
        Profile gravity = new Profile("gravity", 34, 130, "reverse_portal", 9.0D, "entity.shulker.shoot");
        Profile lastStrike = new Profile("last_strike", 40, 140, "lava", 10.0D, "entity.blaze.shoot");

        register("ironbound_warden", slam, shockwave);
        register("hollow_king", summon, shards, summon);
        register("broodmother", roots, summon, slam);
        register("astral_engine", beam, beam, beam);
        register("rootbound", roots, summon, heal);
        register("ashen_tyrant", fire, shockwave, fire);
        register("crystal_devourer", slam, shards, shards);
        register("drowned_sovereign", whirlpool, whirlpool, shockwave);
        register("rift_monarch", rift, summon, rift);
        register("rift_guardian", slam, gravity, shockwave);
        register("the_first_smith", slam, shards, heal, lastStrike);
    }

    private static void register(String bossId, Profile... phases) {
        for (int i = 0; i < phases.length; i++) {
            ABILITIES.put(bossId + "#" + i, phases[i]);
        }
    }

    private BossTelegraph() {
    }

    /**
     * Profile for a boss phase. Never null: an unregistered phase falls back to the generic
     * slam so a new boss can never fire silently.
     */
    public static Profile profile(String bossId, int phaseIndex) {
        Profile profile = ABILITIES.get(bossId + "#" + Math.max(0, phaseIndex));
        if (profile != null) {
            return profile;
        }
        if (phaseIndex > 0) {
            // Fall back to the last authored phase rather than to silence.
            for (int i = phaseIndex - 1; i >= 0; i--) {
                Profile previous = ABILITIES.get(bossId + "#" + i);
                if (previous != null) {
                    return previous;
                }
            }
        }
        return ABILITIES.get("ironbound_warden#0");
    }

    public static boolean has(String bossId, int phaseIndex) {
        return ABILITIES.containsKey(bossId + "#" + Math.max(0, phaseIndex));
    }

    public static int authoredPhases(String bossId) {
        int count = 0;
        while (ABILITIES.containsKey(bossId + "#" + count)) {
            count++;
        }
        return count;
    }
}
