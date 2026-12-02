package dev.almuddaththir.mex.client.codex;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Client mirror of the player's Codex unlocks.
 *
 * <p>Purely a render cache: the server owns the real progress and re-sends the full
 * snapshot on login and after every unlock, so a stale or cleared cache only affects
 * what the book shows until the next update.</p>
 */
public final class CodexClientState {
    private static final Set<String> UNLOCKED = new LinkedHashSet<>();
    private static int total = 0;

    private CodexClientState() {
    }

    public static void apply(Collection<String> ids, int totalEntries) {
        UNLOCKED.clear();
        UNLOCKED.addAll(ids);
        total = totalEntries;
    }

    public static void clear() {
        UNLOCKED.clear();
    }

    public static boolean isUnlocked(String id) {
        return UNLOCKED.contains(id);
    }

    /** Read-only view for common code that needs the raw ids. */
    public static Set<String> unlockedSet() {
        return java.util.Collections.unmodifiableSet(UNLOCKED);
    }

    public static int unlockedCount() {
        return UNLOCKED.size();
    }

    public static int total() {
        return total;
    }

    public static int percent() {
        return total <= 0 ? 0 : (int) Math.round(100.0D * UNLOCKED.size() / total);
    }
}
