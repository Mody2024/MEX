package dev.almuddaththir.mex.weapon;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Weapon mastery: per-player, per-family progression that makes a weapon line stronger
 * the more it is used.
 *
 * <p>State lives in the world save (not on the player) keyed by player UUID, so it
 * survives death, is shared across dimensions and stays server-authoritative: the
 * client is only ever told the result through an action-bar message and the Codex.</p>
 *
 * <p>Each level grants +3% damage, +1.5% attack speed (shorter strike cooldown) and
 * -2% exhaustion, up to {@link #MAX_LEVEL}.</p>
 */
public final class WeaponMastery extends WorldSavedData {
    public static final int MAX_LEVEL = 10;
    private static final String DATA_NAME = "mex_weapon_mastery";

    private final Map<UUID, Map<WeaponFamily, Integer>> experience = new HashMap<>();

    public WeaponMastery() {
        super(DATA_NAME);
    }

    public WeaponMastery(String name) {
        super(name);
    }

    /** The mastery table for this world, or null when called from the client side. */
    public static WeaponMastery get(World world) {
        if (world == null || world.isRemote) {
            return null;
        }
        if (!(world instanceof ServerWorld)) {
            return null;
        }
        net.minecraft.server.MinecraftServer server = world.getServer();
        if (server == null) {
            return null;
        }
        ServerWorld overworld = server.getWorld(net.minecraft.world.World.OVERWORLD);
        if (overworld == null) {
            return null;
        }
        return overworld.getSavedData().getOrCreate(WeaponMastery::new, DATA_NAME);
    }

    // ------------------------------------------------------------------ queries

    public int getExperience(UUID player, WeaponFamily family) {
        Map<WeaponFamily, Integer> line = experience.get(player);
        if (line == null) {
            return 0;
        }
        Integer value = line.get(family);
        return value == null ? 0 : value;
    }

    public int getLevel(UUID player, WeaponFamily family) {
        return levelForExperience(getExperience(player, family));
    }

    public static int getLevel(PlayerEntity player, WeaponFamily family) {
        WeaponMastery mastery = get(player == null ? null : player.world);
        if (mastery == null || player == null) {
            return 0;
        }
        return mastery.getLevel(player.getUniqueID(), family);
    }

    /** Total experience needed to reach a level (level 1 is the first rank). */
    public static int experienceForLevel(int level) {
        if (level <= 0) {
            return 0;
        }
        return (int) Math.round(40.0D * Math.pow(level, 1.45D));
    }

    public static int levelForExperience(int xp) {
        int level = 0;
        for (int candidate = 1; candidate <= MAX_LEVEL; candidate++) {
            if (xp >= experienceForLevel(candidate)) {
                level = candidate;
            } else {
                break;
            }
        }
        return level;
    }

    /** Damage multiplier from mastery (1.0 at level 0). */
    public static float damageMultiplier(int level) {
        return 1.0F + 0.03F * Math.max(0, level);
    }

    /** Cooldown multiplier from mastery (1.0 at level 0, lower is faster). */
    public static float cooldownMultiplier(int level) {
        return Math.max(0.75F, 1.0F - 0.015F * Math.max(0, level));
    }

    /** Exhaustion multiplier from mastery (1.0 at level 0). */
    public static float exhaustionMultiplier(int level) {
        return Math.max(0.70F, 1.0F - 0.02F * Math.max(0, level));
    }

    // ------------------------------------------------------------------ mutation

    /**
     * Adds experience and returns the new level, or -1 when nothing changed.
     */
    public int addExperience(UUID player, WeaponFamily family, int amount) {
        if (player == null || family == null || amount <= 0) {
            return -1;
        }
        Map<WeaponFamily, Integer> line = experience.computeIfAbsent(player,
            key -> new EnumMap<>(WeaponFamily.class));
        int before = levelForExperience(line.getOrDefault(family, 0));
        int capped = Math.min(experienceForLevel(MAX_LEVEL), line.getOrDefault(family, 0) + amount);
        line.put(family, capped);
        int after = levelForExperience(capped);
        markDirty();
        return after > before ? after : -1;
    }

    /** Adds experience for a player and announces level-ups on their action bar. */
    public static int award(PlayerEntity player, WeaponFamily family, int amount) {
        WeaponMastery mastery = get(player == null ? null : player.world);
        if (mastery == null || player == null) {
            return -1;
        }
        int newLevel = mastery.addExperience(player.getUniqueID(), family, amount);
        if (newLevel > 0) {
            player.sendStatusMessage(new net.minecraft.util.text.TranslationTextComponent(
                "message.mex.mastery_level",
                new net.minecraft.util.text.TranslationTextComponent(family.getTranslationKey()),
                new net.minecraft.util.text.StringTextComponent(String.valueOf(newLevel))), true);
            player.world.playSound(null, player.getPosition(),
                net.minecraft.util.SoundEvents.ENTITY_PLAYER_LEVELUP,
                net.minecraft.util.SoundCategory.PLAYERS, 0.5F, 1.4F);
            dev.almuddaththir.mex.codex.CodexProgress.unlock(player, "weapon_mastery");
            dev.almuddaththir.mex.quest.QuestManager.progress(player,
                dev.almuddaththir.mex.quest.Quest.ObjectiveType.CUSTOM,
                "mastery_level_" + newLevel, 1);
        }
        return newLevel;
    }

    // ------------------------------------------------------------------ persistence

    @Override
    public CompoundNBT write(CompoundNBT compound) {
        ListNBT players = new ListNBT();
        for (Map.Entry<UUID, Map<WeaponFamily, Integer>> entry : experience.entrySet()) {
            CompoundNBT playerTag = new CompoundNBT();
            playerTag.putUniqueId("Player", entry.getKey());
            CompoundNBT lines = new CompoundNBT();
            for (Map.Entry<WeaponFamily, Integer> line : entry.getValue().entrySet()) {
                lines.putInt(line.getKey().getId(), line.getValue());
            }
            playerTag.put("Lines", lines);
            players.add(playerTag);
        }
        compound.put("Players", players);
        return compound;
    }

    @Override
    public void read(CompoundNBT compound) {
        experience.clear();
        ListNBT players = compound.getList("Players", 10);
        for (int i = 0; i < players.size(); i++) {
            CompoundNBT playerTag = players.getCompound(i);
            UUID player = playerTag.hasUniqueId("Player") ? playerTag.getUniqueId("Player") : null;
            if (player == null) {
                continue;
            }
            Map<WeaponFamily, Integer> line = new EnumMap<>(WeaponFamily.class);
            CompoundNBT lines = playerTag.getCompound("Lines");
            for (WeaponFamily family : WeaponFamily.values()) {
                if (lines.contains(family.getId())) {
                    line.put(family, lines.getInt(family.getId()));
                }
            }
            experience.put(player, line);
        }
    }
}
