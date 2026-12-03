package dev.almuddaththir.mex.compat;

import net.minecraft.tileentity.TileEntity;

/**
 * Refuses to treat another mod's per-player loot container as shared storage.
 *
 * <p>MEX's dungeon chests are ordinary vanilla chests with MEX loot tables, which is exactly
 * what Lootr converts into per-player inventories. That conversion is the supported
 * integration: MEX never talks to Lootr's API.</p>
 *
 * <p>The hazard runs the other way: if a player links a Lootr chest to a Vault Station, the
 * Vaultling would push items into (or pull items out of) a container whose contents are
 * private to one player. That would duplicate or leak loot. Rather than link against Lootr
 * classes — a hard dependency for an optional mod — the check is by tile-entity class name,
 * which is stable for the 1.16.5 builds this mod targets.</p>
 */
public final class LootrGuard {
    /** Class-name prefixes of Lootr's container tile entities (1.16.5: {@code lootr.TileEntityLootrChest}). */
    private static final String[] PERSONAL_LOOT_TILE_PREFIXES = {
        "lootr.tileentity.",
        "lootr.tileentity.tileentitylootr",
        "noobanidus.mods.lootr."
    };

    private LootrGuard() {
    }

    /** True when the tile belongs to a per-player loot mod and must not be automated. */
    public static boolean isPersonalLootInventory(TileEntity tile) {
        if (tile == null) {
            return false;
        }
        String name = tile.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        for (String prefix : PERSONAL_LOOT_TILE_PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Human-readable reason, used for the linking failure message. */
    public static final String REFUSAL_KEY = "message.mex.vault_linker.personal_loot";
}
