package dev.almuddaththir.mex.quest;

import java.util.Collections;
import java.util.List;

/**
 * A quest definition: a chain node with objectives, rewards, and an unlock gate.
 *
 * <p>Quests are pure data; {@link QuestManager} evaluates objectives against player state
 * so nothing is hardcoded in the UI.</p>
 */
public final class Quest {
    public enum Kind {
        MAIN, SIDE, EXPLORATION, BOSS, CRAFTING, BOUNTY
    }

    public enum ObjectiveType {
        /** Craft (or have crafted) the given registry path. */
        CRAFT,
        /** Kill N of the given entity archetype. */
        KILL,
        /** Use a machine N times. */
        MACHINE_USE,
        /** Discover the given Codex place entry. */
        DISCOVER,
        /** Defeat the named boss. */
        BOSS,
        /** Spend N material units in the Foundry. */
        FORGE,
        /** Any custom trigger fired by gameplay code. */
        CUSTOM
    }

    /** One objective: "do <type> with <target> <required> times". */
    public static final class Objective {
        public final ObjectiveType type;
        public final String target;
        public final int required;

        public Objective(ObjectiveType type, String target, int required) {
            this.type = type;
            this.target = target;
            this.required = required;
        }

        public String describeKey() {
            return "quest.mex.objective." + type.name().toLowerCase();
        }
    }

    public final String id;
    public final Kind kind;
    public final int order;
    public final List<Objective> objectives;
    public final List<String> requires;
    public final String rewardItem;
    public final int rewardCount;
    public final String unlockCodexEntry;
    public final boolean repeatable;

    public Quest(String id, Kind kind, int order, List<Objective> objectives, List<String> requires,
                 String rewardItem, int rewardCount, String unlockCodexEntry, boolean repeatable) {
        this.id = id;
        this.kind = kind;
        this.order = order;
        this.objectives = Collections.unmodifiableList(objectives);
        this.requires = Collections.unmodifiableList(requires);
        this.rewardItem = rewardItem;
        this.rewardCount = rewardCount;
        this.unlockCodexEntry = unlockCodexEntry;
        this.repeatable = repeatable;
    }

    public String getTitleKey() {
        return "quest.mex." + id + ".title";
    }

    public String getDescriptionKey() {
        return "quest.mex." + id + ".desc";
    }

    public String getCategoryKey() {
        return "quest.mex.category." + kind.name().toLowerCase();
    }
}
