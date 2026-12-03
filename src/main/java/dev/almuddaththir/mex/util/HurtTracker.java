package dev.almuddaththir.mex.util;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Remembers when each player last took damage, so the Counter enchantment can measure how
 * fresh a wound is.
 *
 * <p>Vanilla's {@code getLastDamageSource()} drops the source after 40 game ticks and exposes
 * no timestamp, so the age of the hit has to be recorded when it happens. The map is bounded:
 * entries older than {@link #RETENTION_TICKS} are pruned on write, so a long server session
 * cannot accumulate them.</p>
 */
public final class HurtTracker {
    /** Longest age the Counter enchantment can care about, with headroom. */
    public static final int RETENTION_TICKS = 200;

    private static final Map<UUID, Long> LAST_HURT = new HashMap<>();

    private HurtTracker() {
    }

    public static void record(PlayerEntity player, long gameTime) {
        if (player == null) {
            return;
        }
        if (LAST_HURT.size() > 64) {
            prune(gameTime);
        }
        LAST_HURT.put(player.getUniqueID(), gameTime);
    }

    /** Ticks since the player last took damage, or {@link Integer#MAX_VALUE} if never. */
    public static int ageTicks(PlayerEntity player, long gameTime) {
        Long stamp = LAST_HURT.get(player.getUniqueID());
        if (stamp == null) {
            return Integer.MAX_VALUE;
        }
        long age = gameTime - stamp;
        return age < 0 ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, age);
    }

    private static void prune(long gameTime) {
        Iterator<Map.Entry<UUID, Long>> iterator = LAST_HURT.entrySet().iterator();
        while (iterator.hasNext()) {
            if (gameTime - iterator.next().getValue() > RETENTION_TICKS) {
                iterator.remove();
            }
        }
    }
}
