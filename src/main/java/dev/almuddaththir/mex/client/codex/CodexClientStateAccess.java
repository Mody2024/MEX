package dev.almuddaththir.mex.client.codex;

import java.util.Set;

/**
 * Dist-safe accessor for the client Codex cache.
 *
 * <p>Exists so common code can ask "what does this player know?" without referencing a
 * client-only class directly; the JVM only loads this on the client.</p>
 */
public final class CodexClientStateAccess {
    private CodexClientStateAccess() {
    }

    public static Set<String> snapshot() {
        return CodexClientState.unlockedSet();
    }
}
