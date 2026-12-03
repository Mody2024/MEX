package dev.almuddaththir.mex.client;

import dev.almuddaththir.mex.net.VaultlingSyncMessage;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Client-side mirror of the last Vaultling snapshot.
 *
 * <p>Read-only: the screen uses it for filter/protection markers and statistics. Nothing here
 * is ever sent back to the server as authority.</p>
 */
public final class ClientVaultlingState {
    private static int entityId = -1;
    private static int podLevel;
    private static int capacity = 9;
    private static int stored;
    private static String[] filters = new String[0];
    private static Set<String> protectedItems = Collections.emptySet();

    public static void accept(VaultlingSyncMessage message) {
        entityId = message.getEntityId();
        podLevel = message.getPodLevel();
        capacity = message.getCapacity();
        stored = message.getStored();
        filters = message.getFilters();
        Set<String> protectedSet = new HashSet<>();
        Collections.addAll(protectedSet, message.getProtectedItems());
        protectedItems = Collections.unmodifiableSet(protectedSet);
    }

    public static boolean matches(int id) {
        return entityId == id;
    }

    public static int getPodLevel() {
        return podLevel;
    }

    public static int getCapacity() {
        return capacity;
    }

    public static int getStored() {
        return stored;
    }

    public static String getFilter(int slot) {
        return slot >= 0 && slot < filters.length && filters[slot] != null ? filters[slot] : "";
    }

    public static boolean hasFilter(int slot) {
        return !getFilter(slot).isEmpty();
    }

    public static boolean isProtected(String itemId) {
        return itemId != null && protectedItems.contains(itemId);
    }

    public static Set<String> getProtectedItems() {
        return protectedItems;
    }

    public static void clear() {
        entityId = -1;
        filters = new String[0];
        protectedItems = Collections.emptySet();
    }

    private ClientVaultlingState() {
    }
}
