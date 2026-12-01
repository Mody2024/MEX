package dev.almuddaththir.mex.codex;

/** Top-level Codex sections. */
public enum CodexCategory {
    WEAPONS("weapons"),
    MATERIALS("materials"),
    MACHINES("machines"),
    CREATURES("creatures"),
    BOSSES("bosses"),
    PLACES("places"),
    QUESTS("quests"),
    COMPANIONS("companions");

    private final String id;

    CodexCategory(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getTranslationKey() {
        return "codex.mex.category." + id;
    }

    public static CodexCategory byId(String id) {
        for (CodexCategory category : values()) {
            if (category.id.equals(id)) {
                return category;
            }
        }
        return WEAPONS;
    }
}
