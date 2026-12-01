package dev.almuddaththir.mex.quest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.almuddaththir.mex.quest.Quest.Kind;
import static dev.almuddaththir.mex.quest.Quest.ObjectiveType;

/**
 * The MEX quest chain: a main story line that unlocks machines and bosses, plus side
 * quests, exploration goals, crafting goals, boss bounties and repeatable bounties.
 */
public final class QuestRegistry {
    private static final Map<String, Quest> QUESTS = new LinkedHashMap<>();

    private static void add(Quest quest) {
        QUESTS.put(quest.id, quest);
    }

    private static Quest.Objective o(ObjectiveType type, String target, int required) {
        return new Quest.Objective(type, target, required);
    }

    static {
        // ---------------- MAIN LINE ----------------
        add(new Quest("first_forge", Kind.MAIN, 0,
            Arrays.asList(o(ObjectiveType.CRAFT, "foundry", 1), o(ObjectiveType.CRAFT, "weapon_head", 1)),
            Collections.emptyList(), "mex:copper_ingot", 4, "machine_foundry", false));

        add(new Quest("first_weapon", Kind.MAIN, 1,
            Arrays.asList(o(ObjectiveType.CRAFT, "copper_spear", 1), o(ObjectiveType.MACHINE_USE, "assembler", 1)),
            Arrays.asList("first_forge"), "mex:weapon_binding", 2, "weapon_spear", false));

        add(new Quest("proving_grounds", Kind.MAIN, 2,
            Arrays.asList(o(ObjectiveType.KILL, "hollow_soldier", 5), o(ObjectiveType.KILL, "bandit", 2)),
            Arrays.asList("first_weapon"), "mex:steel_ingot", 2, "creature_hollow_soldier", false));

        add(new Quest("alloy_trial", Kind.MAIN, 3,
            Arrays.asList(o(ObjectiveType.CRAFT, "bronze_ingot", 4), o(ObjectiveType.MACHINE_USE, "alloy", 2)),
            Arrays.asList("proving_grounds"), "mex:steel_blend", 4, "machine_alloy", false));

        add(new Quest("tempered_edge", Kind.MAIN, 4,
            Arrays.asList(o(ObjectiveType.MACHINE_USE, "tempering", 3), o(ObjectiveType.CRAFT, "steel_greatsword", 1)),
            Arrays.asList("alloy_trial"), "mex:weapon_attachment", 1, "machine_tempering", false));

        add(new Quest("warden_of_iron", Kind.BOSS, 5,
            Arrays.asList(o(ObjectiveType.BOSS, "ironbound_warden", 1)),
            Arrays.asList("tempered_edge"), "mex:steel_ingot", 6, "boss_ironbound_warden", false));

        add(new Quest("the_hollow_crown", Kind.BOSS, 6,
            Arrays.asList(o(ObjectiveType.BOSS, "hollow_king", 1)),
            Arrays.asList("warden_of_iron"), "minecraft:bone_block", 4, "boss_hollow_king", false));

        add(new Quest("into_the_deep", Kind.EXPLORATION, 7,
            Arrays.asList(o(ObjectiveType.KILL, "deep_maw", 1),
                o(ObjectiveType.DISCOVER, "place_caves", 1)),
            Arrays.asList("the_hollow_crown"), "mex:flint_shard", 6, "place_caves", false));

        add(new Quest("the_first_smith", Kind.MAIN, 8,
            Arrays.asList(o(ObjectiveType.BOSS, "the_first_smith", 1),
                o(ObjectiveType.CRAFT, "netherite_greatsword", 1)),
            Arrays.asList("into_the_deep"), "mex:steel_ingot", 12, "boss_the_first_smith", false));

        // ---------------- SIDE / EXPLORATION ----------------
        add(new Quest("nether_expedition", Kind.EXPLORATION, 0,
            Arrays.asList(o(ObjectiveType.DISCOVER, "place_nether", 1), o(ObjectiveType.KILL, "ash_walker", 4)),
            Arrays.asList("first_weapon"), "mex:slag", 4, "place_nether", false));

        add(new Quest("end_of_the_line", Kind.EXPLORATION, 1,
            Arrays.asList(o(ObjectiveType.DISCOVER, "place_end", 1), o(ObjectiveType.KILL, "voidling", 3)),
            Arrays.asList("the_first_smith"), "mex:steel_nugget", 8, "place_end", false));

        add(new Quest("vaultling_bond", Kind.SIDE, 2,
            Arrays.asList(o(ObjectiveType.CRAFT, "vault_core", 1)),
            Arrays.asList("first_forge"), "mex:weapon_binding", 2, "companion_vaultling", false));

        add(new Quest("rigging_up", Kind.SIDE, 3,
            Arrays.asList(o(ObjectiveType.CRAFT, "traverse_rig", 1), o(ObjectiveType.CUSTOM, "grapple_use", 5)),
            Arrays.asList("first_forge"), "mex:weapon_attachment", 1, "traverse_rig", false));

        add(new Quest("salvage_run", Kind.SIDE, 4,
            Arrays.asList(o(ObjectiveType.MACHINE_USE, "salvage", 5)),
            Arrays.asList("first_weapon"), "mex:steel_nugget", 6, "machine_salvage", false));

        add(new Quest("master_at_arms", Kind.SIDE, 6,
            Arrays.asList(o(ObjectiveType.CUSTOM, "mastery_level_5", 1)),
            Arrays.asList("first_weapon"), "mex:weapon_head", 4, "weapon_mastery", false));

        add(new Quest("runic_inscription", Kind.CRAFTING, 5,
            Arrays.asList(o(ObjectiveType.MACHINE_USE, "rune", 2), o(ObjectiveType.CRAFT, "diamond_dagger", 1)),
            Arrays.asList("tempered_edge"), "mex:weapon_attachment", 2, "machine_rune", false));

        add(new Quest("master_of_steel", Kind.CRAFTING, 6,
            Arrays.asList(o(ObjectiveType.CRAFT, "steel_halberd", 1), o(ObjectiveType.CRAFT, "steel_glaive", 1),
                o(ObjectiveType.CRAFT, "steel_flail", 1)),
            Arrays.asList("tempered_edge"), "mex:steel_ingot", 8, "weapon_halberd", false));

        // ---------------- BOSS BOUNTIES ----------------
        String[] bosses = { "broodmother", "astral_engine", "rootbound", "ashen_tyrant",
            "crystal_devourer", "drowned_sovereign", "rift_monarch", "rift_guardian" };
        int order = 0;
        for (String boss : bosses) {
            add(new Quest("bounty_" + boss, Kind.BOSS, order++,
                Arrays.asList(o(ObjectiveType.BOSS, boss, 1)),
                Arrays.asList("warden_of_iron"), "mex:steel_ingot", 6, "boss_" + boss, false));
        }

        // ---------------- REPEATABLE BOUNTIES ----------------
        add(new Quest("bounty_hollows", Kind.BOUNTY, 0,
            Arrays.asList(o(ObjectiveType.KILL, "hollow_soldier", 10)),
            Arrays.asList("proving_grounds"), "mex:copper_nugget", 12, null, true));
        add(new Quest("bounty_crypt", Kind.BOUNTY, 1,
            Arrays.asList(o(ObjectiveType.KILL, "crypt_archer", 6), o(ObjectiveType.KILL, "grave_knight", 1)),
            Arrays.asList("proving_grounds"), "mex:steel_nugget", 6, null, true));
        add(new Quest("bounty_forge", Kind.BOUNTY, 2,
            Arrays.asList(o(ObjectiveType.KILL, "iron_husk", 6), o(ObjectiveType.KILL, "forge_sentinel", 1)),
            Arrays.asList("alloy_trial"), "mex:steel_ingot", 3, null, true));
        add(new Quest("bounty_nether", Kind.BOUNTY, 3,
            Arrays.asList(o(ObjectiveType.KILL, "ash_walker", 8), o(ObjectiveType.KILL, "ashfiend", 2)),
            Arrays.asList("nether_expedition"), "mex:slag", 6, null, true));
        add(new Quest("bounty_void", Kind.BOUNTY, 4,
            Arrays.asList(o(ObjectiveType.KILL, "voidling", 8), o(ObjectiveType.KILL, "rift_wraith", 4)),
            Arrays.asList("end_of_the_line"), "minecraft:ender_pearl", 3, null, true));
    }

    public static Quest get(String id) {
        return QUESTS.get(id);
    }

    public static List<Quest> all() {
        return new ArrayList<>(QUESTS.values());
    }

    public static List<Quest> byKind(Kind kind) {
        List<Quest> out = new ArrayList<>();
        for (Quest quest : QUESTS.values()) {
            if (quest.kind == kind) {
                out.add(quest);
            }
        }
        return out;
    }

    public static int size() {
        return QUESTS.size();
    }

    private QuestRegistry() {
    }
}
