package dev.almuddaththir.mex.quest;

import dev.almuddaththir.mex.codex.CodexProgress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Server-side quest evaluation and completion.
 *
 * <p>Progress lives on the player's persistent Forge NBT alongside Codex unlocks, so it
 * survives death, dimension changes and relogging, and each player progresses separately.</p>
 */
public final class QuestManager {
    private static final String ROOT = "MexQuests";

    /** Fires an objective progress event for one player. */
    public static void progress(PlayerEntity player, Quest.ObjectiveType type, String target, int amount) {
        if (player == null || player.world.isRemote || amount <= 0) {
            return;
        }
        boolean changed = false;
        for (Quest quest : QuestRegistry.all()) {
            if (!isUnlockedFor(player, quest) || isComplete(player, quest)) {
                continue;
            }
            for (int i = 0; i < quest.objectives.size(); i++) {
                Quest.Objective objective = quest.objectives.get(i);
                if (objective.type != type) {
                    continue;
                }
                if (!matches(objective.target, target)) {
                    continue;
                }
                int current = getProgress(player, quest.id, i);
                int next = Math.min(objective.required, current + amount);
                if (next != current) {
                    setProgress(player, quest.id, i, next);
                    changed = true;
                }
            }
            if (isComplete(player, quest)) {
                complete(player, quest);
                changed = true;
            }
        }
        if (changed) {
            save(player);
        }
    }

    private static boolean matches(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return expected.equals(actual) || "*".equals(expected);
    }

    private static void complete(PlayerEntity player, Quest quest) {
        grantReward(player, quest);
        if (quest.unlockCodexEntry != null) {
            CodexProgress.unlock(player, quest.unlockCodexEntry);
        }
        player.sendStatusMessage(new TranslationTextComponent("quest.mex.completed", quest.getTitleKey()), false);
        if (quest.repeatable) {
            // Repeatable bounties reset rather than finish, so the bounty loop continues.
            net.minecraft.nbt.CompoundNBT tag = data(player);
            net.minecraft.nbt.CompoundNBT quests = tag.getCompound(ROOT);
            quests.remove(quest.id);
            tag.put(ROOT, quests);
        } else {
            setFlag(player, quest.id + ":done");
        }
    }

    private static void grantReward(PlayerEntity player, Quest quest) {
        if (quest.rewardItem == null) {
            return;
        }
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(quest.rewardItem));
        if (item != null) {
            player.inventory.addItemStackToInventory(new ItemStack(item, Math.max(1, quest.rewardCount)));
            player.inventory.markDirty();
        }
        if (player instanceof net.minecraft.entity.player.ServerPlayerEntity) {
            ((net.minecraft.entity.player.ServerPlayerEntity) player).giveExperiencePoints(25);
        }
    }

    public static boolean isComplete(PlayerEntity player, Quest quest) {
        for (int i = 0; i < quest.objectives.size(); i++) {
            if (getProgress(player, quest.id, i) < quest.objectives.get(i).required) {
                return false;
            }
        }
        return true;
    }

    public static boolean isUnlockedFor(PlayerEntity player, Quest quest) {
        if (quest.requires.isEmpty()) {
            return true;
        }
        for (String requirement : quest.requires) {
            if (!hasFlag(player, requirement + ":done")) {
                return false;
            }
        }
        return true;
    }

    public static List<Quest> activeFor(PlayerEntity player) {
        List<Quest> out = new ArrayList<>();
        for (Quest quest : QuestRegistry.all()) {
            if (isUnlockedFor(player, quest) && !isComplete(player, quest)) {
                out.add(quest);
            }
        }
        return out;
    }

    public static int getProgress(PlayerEntity player, String questId, int objectiveIndex) {
        return data(player).getCompound(ROOT).getCompound(questId).getInt("o" + objectiveIndex);
    }

    private static void setProgress(PlayerEntity player, String questId, int index, int value) {
        net.minecraft.nbt.CompoundNBT tag = data(player);
        net.minecraft.nbt.CompoundNBT quests = tag.getCompound(ROOT);
        net.minecraft.nbt.CompoundNBT quest = quests.getCompound(questId);
        quest.putInt("o" + index, value);
        quests.put(questId, quest);
        tag.put(ROOT, quests);
    }

    private static void setFlag(PlayerEntity player, String flag) {
        net.minecraft.nbt.CompoundNBT tag = data(player);
        Set<String> flags = new LinkedHashSet<>(java.util.Arrays.asList(
            tag.getCompound(ROOT).getString("flags").split(",")));
        flags.add(flag);
        tag.getCompound(ROOT).putString("flags", String.join(",", flags));
        tag.put(ROOT, tag.getCompound(ROOT));
    }

    private static boolean hasFlag(PlayerEntity player, String flag) {
        String raw = data(player).getCompound(ROOT).getString("flags");
        if (raw.isEmpty()) {
            return false;
        }
        for (String part : raw.split(",")) {
            if (part.equals(flag)) {
                return true;
            }
        }
        return false;
    }

    private static net.minecraft.nbt.CompoundNBT data(PlayerEntity player) {
        return player.getPersistentData();
    }

    private static void save(PlayerEntity player) {
        if (player instanceof net.minecraft.entity.player.ServerPlayerEntity) {
            ((net.minecraft.entity.player.ServerPlayerEntity) player).getPersistentData();
        }
    }

    /** Snapshot for the Codex UI: quest id -> completion counts. */
    public static Map<String, int[]> snapshot(PlayerEntity player) {
        Map<String, int[]> out = new HashMap<>();
        for (Quest quest : QuestRegistry.all()) {
            int[] counts = new int[quest.objectives.size()];
            for (int i = 0; i < counts.length; i++) {
                counts[i] = getProgress(player, quest.id, i);
            }
            out.put(quest.id, counts);
        }
        return out;
    }

    private QuestManager() {
    }
}
