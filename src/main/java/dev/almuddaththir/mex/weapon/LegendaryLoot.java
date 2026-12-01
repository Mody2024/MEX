package dev.almuddaththir.mex.weapon;

import dev.almuddaththir.mex.registry.MexItems;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Legendary acquisition: each boss has a guaranteed signature legendary on its first
 * kill, then a low chance afterwards, so legendaries are earned through boss fights
 * rather than being craftable.
 */
public final class LegendaryLoot {
    private static final Map<String, String> BOSS_DROPS = new HashMap<>();
    private static final Map<String, Integer> ATTEMPTS = new HashMap<>();

    static {
        BOSS_DROPS.put("ironbound_warden", "kingsguard");
        BOSS_DROPS.put("hollow_king", "oathkeeper");
        BOSS_DROPS.put("broodmother", "returning_echo");
        BOSS_DROPS.put("astral_engine", "skyfall");
        BOSS_DROPS.put("rootbound", "orefinder");
        BOSS_DROPS.put("ashen_tyrant", "emberfang");
        BOSS_DROPS.put("crystal_devourer", "crimson_needle");
        BOSS_DROPS.put("drowned_sovereign", "stormpiercer");
        BOSS_DROPS.put("rift_monarch", "soulchain");
        BOSS_DROPS.put("rift_guardian", "widowmaker");
        BOSS_DROPS.put("the_first_smith", "titanfall");
    }

    /**
     * Attempts a legendary drop for a boss kill. The first kill per boss per player is
     * guaranteed; later kills have a 12% chance.
     */
    public static void award(PlayerEntity player, String bossId) {
        String legendaryId = BOSS_DROPS.get(bossId);
        if (legendaryId == null || player == null || player.world.isRemote) {
            return;
        }
        String key = bossId + ":" + legendaryId;
        boolean firstKill = !player.getPersistentData().getBoolean("MexLegendary_" + bossId);
        if (!firstKill && player.world.rand.nextFloat() > 0.12F) {
            ATTEMPTS.merge(key, 1, Integer::sum);
            return;
        }
        dev.almuddaththir.mex.registry.MexItems.LEGENDARIES.get(legendaryId).ifPresent(item -> {
            ItemStack stack = new ItemStack(item);
            if (!player.inventory.addItemStackToInventory(stack)) {
                player.dropItem(stack, false);
            }
            player.sendStatusMessage(new TranslationTextComponent("message.mex.legendary_drop",
                stack.getDisplayName()), false);
            player.world.playSound(null, player.getPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundCategory.PLAYERS, 1.0F, 1.0F);
        });
        player.getPersistentData().putBoolean("MexLegendary_" + bossId, true);
    }

    /** 13 legendaries are obtainable from the 11 bosses; two come from world loot. */
    public static String sourceOf(String legendaryId) {
        for (Map.Entry<String, String> entry : BOSS_DROPS.entrySet()) {
            if (entry.getValue().equals(legendaryId)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static int attemptsFor(String bossId, String legendaryId) {
        return ATTEMPTS.getOrDefault(bossId + ":" + legendaryId, 0);
    }

    private LegendaryLoot() {
    }
}
