package dev.almuddaththir.mex.compat;

import dev.almuddaththir.mex.Mex;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.fml.ModList;

/**
 * Optional integration detection.
 *
 * <p>Nothing here is required. Inventory integrations use Forge capabilities and
 * Lootr support is deliberately data-driven: MEX dungeon loot is assigned to vanilla
 * chest tile entities through vanilla loot tables, allowing Lootr's 1.16.5 chest
 * conversion to provide per-player inventories without a hard dependency or API link.</p>
 */
public final class MexCompat {
    public static final String IRON_CHESTS = "ironchest";
    public static final String STORAGE_DRAWERS = "storagedrawers";
    public static final String CURIOS = "curios";
    public static final String BACKPACKS = "backpack";
    public static final String SOPHISTICATED_BACKPACKS = "sophisticatedbackpacks";
    public static final String MEKANISM = "mekanism";
    public static final String THERMAL = "thermal";
    public static final String LOOTR = "lootr";

    private static final Map<String, Boolean> PRESENCE = new LinkedHashMap<>();

    public static void detect() {
        check(IRON_CHESTS);
        check(STORAGE_DRAWERS);
        check(CURIOS);
        check(BACKPACKS);
        check(SOPHISTICATED_BACKPACKS);
        check(MEKANISM);
        check(THERMAL);
        check(LOOTR);
        Mex.LOGGER.info("MEX compatibility scan: {}", PRESENCE);
        if (isLoaded(LOOTR)) {
            Mex.LOGGER.info("Lootr detected: MEX dungeon chests use vanilla loot tables and are eligible for Lootr per-player loot conversion.");
        }
    }

    private static void check(String modId) {
        boolean loaded;
        try {
            loaded = ModList.get().isLoaded(modId);
        } catch (Throwable ignored) {
            loaded = false;
        }
        PRESENCE.put(modId, loaded);
    }

    public static boolean isLoaded(String modId) {
        Boolean value = PRESENCE.get(modId);
        if (value != null) {
            return value;
        }
        try {
            return ModList.get().isLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Map<String, Boolean> snapshot() {
        return Collections.unmodifiableMap(PRESENCE);
    }

    private MexCompat() {
    }
}
