package dev.almuddaththir.mex.entity;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Boss definitions: phase thresholds, mechanics, and arena requirements.
 *
 * <p>Each boss has genuinely different phases rather than a single stat block.</p>
 */
public final class BossArchetypes {
    private static final List<String> BOSS_IDS = Arrays.asList(
        "ironbound_warden", "hollow_king", "broodmother", "astral_engine", "rootbound",
        "ashen_tyrant", "crystal_devourer", "drowned_sovereign", "rift_monarch",
        "rift_guardian", "the_first_smith");

    private static final Map<String, BossPhase[]> PHASES = new LinkedHashMap<>();
    private static final Map<String, String> MECHANICS = new LinkedHashMap<>();

    static {
        PHASES.put("ironbound_warden", new BossPhase[] {
            new BossPhase(1.0D, "melee slam"), new BossPhase(0.6D, "shield charge + shockwave"),
            new BossPhase(0.25D, "molten armor, faster slams") });
        MECHANICS.put("ironbound_warden", "Gains armor and knockback resistance in phase 3; shockwave damages nearby players.");

        PHASES.put("hollow_king", new BossPhase[] {
            new BossPhase(1.0D, "skeleton summons"), new BossPhase(0.55D, "bone rain"),
            new BossPhase(0.2D, "resurrects two grave knights") });
        MECHANICS.put("hollow_king", "Summons hollow soldiers, then rains bone shards, then raises elite guards.");

        PHASES.put("broodmother", new BossPhase[] {
            new BossPhase(1.0D, "web spit"), new BossPhase(0.5D, "spawns cave leapers"),
            new BossPhase(0.2D, "enrage: triple strike") });
        MECHANICS.put("broodmother", "Lays web traps, spawns broodlings, and enrages below 20% health.");

        PHASES.put("astral_engine", new BossPhase[] {
            new BossPhase(1.0D, "beam sweep"), new BossPhase(0.5D, "orbital volley"),
            new BossPhase(0.2D, "overdrive") });
        MECHANICS.put("astral_engine", "Ranged construct. Beam telegraphs then fires; overdrive doubles fire rate.");

        PHASES.put("rootbound", new BossPhase[] {
            new BossPhase(1.0D, "thorn roots"), new BossPhase(0.5D, "treant summons"),
            new BossPhase(0.2D, "regrowth") });
        MECHANICS.put("rootbound", "Roots slow the player; heals itself in phase 3 unless the heart is struck.");

        PHASES.put("ashen_tyrant", new BossPhase[] {
            new BossPhase(1.0D, "flame cleave"), new BossPhase(0.45D, "eruption"),
            new BossPhase(0.15D, "immolation") });
        MECHANICS.put("ashen_tyrant", "Sets the ground alight and erupts on death-year; spreads fire in phase 3.");

        PHASES.put("crystal_devourer", new BossPhase[] {
            new BossPhase(1.0D, "crystal bite"), new BossPhase(0.5D, "shard burst"),
            new BossPhase(0.2D, "crystalline armor") });
        MECHANICS.put("crystal_devourer", "Shard bursts reflect a fraction of melee damage in phase 3.");

        PHASES.put("drowned_sovereign", new BossPhase[] {
            new BossPhase(1.0D, "tide crush"), new BossPhase(0.5D, "whirlpool"),
            new BossPhase(0.2D, "sovereign's wrath") });
        MECHANICS.put("drowned_sovereign", "Pulls players into whirlpools and floods the arena corners.");

        PHASES.put("rift_monarch", new BossPhase[] {
            new BossPhase(1.0D, "rift bolt"), new BossPhase(0.5D, "void tears"),
            new BossPhase(0.2D, "monarch's court") });
        MECHANICS.put("rift_monarch", "Teleports, opens damaging tears, and summons voidlings in the final phase.");

        PHASES.put("rift_guardian", new BossPhase[] {
            new BossPhase(1.0D, "guard stance"), new BossPhase(0.5D, "gravity pulse"),
            new BossPhase(0.2D, "shatter") });
        MECHANICS.put("rift_guardian", "Alternates between an armored guard stance and gravity pulses.");

        PHASES.put("the_first_smith", new BossPhase[] {
            new BossPhase(1.0D, "forge hammer"), new BossPhase(0.66D, "anvil rain"),
            new BossPhase(0.33D, "masterwork"), new BossPhase(0.1D, "last strike") });
        MECHANICS.put("the_first_smith", "Final boss. Repairs itself by consuming player-dropped MEX weapons; "
            + "only weak while repairing.");
    }

    public static boolean isBoss(String id) {
        return BOSS_IDS.contains(id);
    }

    public static BossPhase[] phases(String id) {
        BossPhase[] phases = PHASES.get(id);
        return phases == null ? new BossPhase[] { new BossPhase(1.0D, "melee") } : phases;
    }

    public static String mechanics(String id) {
        return MECHANICS.getOrDefault(id, "Standard melee.");
    }

    public static List<String> ids() {
        return BOSS_IDS;
    }

    /** One health threshold and the mechanic that unlocks there. */
    public static final class BossPhase {
        public final double threshold;
        public final String mechanic;

        public BossPhase(double threshold, String mechanic) {
            this.threshold = threshold;
            this.mechanic = mechanic;
        }

        public String getTranslationKey() {
            return "boss.mex.phase." + mechanic;
        }
    }

    private BossArchetypes() {
    }
}
