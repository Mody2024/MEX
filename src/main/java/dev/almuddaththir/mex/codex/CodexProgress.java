package dev.almuddaththir.mex.codex;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.nbt.StringNBT;
import net.minecraftforge.common.util.Constants;

/**
 * Per-player Codex progress, persisted on the player's Forge persistent NBT.
 *
 * <p>Progress is server-authoritative: unlocks are granted by gameplay triggers
 * (crafting, kills, machine use, exploration) and synced to the client through the
 * Codex screen's container data.</p>
 */
public final class CodexProgress {
    private static final String ROOT = "MexCodex";

    private final Set<String> unlocked = new LinkedHashSet<>();
    private int questStage = 0;

    public boolean isUnlocked(String id) {
        return unlocked.contains(id);
    }

    public boolean unlock(String id) {
        return unlocked.add(id);
    }

    public Set<String> getUnlocked() {
        return unlocked;
    }

    public int getQuestStage() {
        return questStage;
    }

    public void setQuestStage(int stage) {
        this.questStage = Math.max(this.questStage, stage);
    }

    public int percentComplete() {
        int total = CodexRegistry.size();
        return total == 0 ? 0 : (int) Math.round(100.0D * unlocked.size() / total);
    }

    public List<CodexEntry> unlockedIn(CodexCategory category) {
        List<CodexEntry> out = new ArrayList<>();
        for (CodexEntry entry : CodexRegistry.byCategory(category)) {
            if (unlocked.contains(entry.getId())) {
                out.add(entry);
            }
        }
        return out;
    }

    public CompoundNBT write() {
        CompoundNBT tag = new CompoundNBT();
        ListNBT list = new ListNBT();
        for (String id : unlocked) {
            list.add(StringNBT.valueOf(id));
        }
        tag.put("Unlocked", list);
        tag.putInt("Stage", questStage);
        return tag;
    }

    public void read(CompoundNBT tag) {
        unlocked.clear();
        ListNBT list = tag.getList("Unlocked", Constants.NBT.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            unlocked.add(list.getString(i));
        }
        questStage = tag.getInt("Stage");
    }

    // ---- Player persistent data access ----------------------------------

    public static CodexProgress get(PlayerEntity player) {
        CompoundNBT data = player.getPersistentData();
        CompoundNBT root = data.contains(ROOT, Constants.NBT.TAG_COMPOUND)
            ? data.getCompound(ROOT) : new CompoundNBT();
        CodexProgress progress = new CodexProgress();
        progress.read(root);
        return progress;
    }

    public static void save(PlayerEntity player, CodexProgress progress) {
        player.getPersistentData().put(ROOT, progress.write());
    }

    /** Convenience helper used by gameplay hooks. */
    public static boolean unlock(PlayerEntity player, String entryId) {
        CodexProgress progress = get(player);
        boolean changed = progress.unlock(entryId);
        if (changed) {
            save(player, progress);
            // The client keeps only a render cache, so it must be told about the change.
            if (player instanceof net.minecraft.entity.player.ServerPlayerEntity) {
                dev.almuddaththir.mex.net.MexNetwork.sendCodexSync(
                    (net.minecraft.entity.player.ServerPlayerEntity) player);
            }
        }
        return changed;
    }

    /**
     * Full progress snapshot for a player. Safe on both sides: the server reads its own
     * persistent data, the client reads the mirror it was last sent.
     */
    public static Set<String> syncedUnlocked(PlayerEntity player) {
        if (player.world.isRemote) {
            return dev.almuddaththir.mex.client.codex.CodexClientStateAccess.snapshot();
        }
        return get(player).getUnlocked();
    }

    public static void advanceQuest(PlayerEntity player, int stage) {
        CodexProgress progress = get(player);
        progress.setQuestStage(stage);
        save(player, progress);
    }
}
