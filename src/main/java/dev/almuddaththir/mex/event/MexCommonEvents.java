package dev.almuddaththir.mex.event;

import dev.almuddaththir.mex.codex.CodexProgress;
import dev.almuddaththir.mex.item.MexMeleeWeaponItem;
import dev.almuddaththir.mex.machine.TileDummy;
import dev.almuddaththir.mex.registry.MexItems;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Server-side gameplay hooks: swings resolve MEX combat, the dummy meters damage,
 * and gameplay actions unlock Codex knowledge.
 */
public final class MexCommonEvents {
    private MexCommonEvents() {
    }

    /** Intercepts melee damage so MEX weapons resolve their own strike once. */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getSource().getTrueSource() instanceof PlayerEntity)) {
            return;
        }
        PlayerEntity player = (PlayerEntity) event.getSource().getTrueSource();
        if (player.world.isRemote) {
            return;
        }
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof MexMeleeWeaponItem)) {
            return;
        }
        LivingEntity target = event.getEntityLiving();
        if (event.getAmount() > 0.0F && target instanceof PlayerEntity) {
            float damage = TileDummy.intercept(target, event.getAmount());
            if (damage <= 0.0F) {
                event.setCanceled(true);
                return;
            }
        }
        MexMeleeWeaponItem weapon = (MexMeleeWeaponItem) stack.getItem();
        MexMeleeWeaponItem.StrikeOutcome outcome = weapon.performStrike(player, player.world,
            stack, 0.55F, true);
        if (outcome.hit) {
            player.getCooldownTracker().setCooldown(weapon, outcome.cooldown);
            if (outcome.damagedItem) {
                stack.damageItem(1, player, e -> e.sendBreakAnimation(
                    net.minecraft.inventory.EquipmentSlotType.MAINHAND));
            }
            CodexProgress.unlock(player, "weapon_" + weapon.getFamily().getId());
        }
        // The vanilla application is replaced by the MEX resolution above.
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getPlayer().world.isRemote) {
            return;
        }
        CodexProgress.unlock(event.getPlayer(), "weapon_spear");
    }

    /** Crafting anything MEX unlocks the matching Codex entry. */
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack stack = event.getCrafting();
        if (stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return;
        }
        String path = stack.getItem().getRegistryName().getPath();
        if (path.contains("_")) {
            String family = path.substring(path.lastIndexOf('_') + 1);
            CodexProgress.unlock(event.getPlayer(), "weapon_" + family);
        }
        if (stack.getItem() == MexItems.CODEX.get()) {
            CodexProgress.unlock(event.getPlayer(), "quest_first_forge");
        }
        if (stack.getItem() == MexItems.TRAVERSE_RIG.get()) {
            CodexProgress.unlock(event.getPlayer(), "traverse_rig");
        }
        if (stack.getItem() == MexItems.VAULT_CORE.get()) {
            CodexProgress.unlock(event.getPlayer(), "companion_vaultling");
        }
    }

    /** Machine placement unlocks machine research. */
    @SubscribeEvent
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayerEntity)) {
            return;
        }
        ServerPlayerEntity player = (ServerPlayerEntity) event.getEntity();
        String path = event.getPlacedBlock().getBlock().getRegistryName() == null ? ""
            : event.getPlacedBlock().getBlock().getRegistryName().getPath();
        switch (path) {
            case "foundry": CodexProgress.unlock(player, "machine_foundry"); break;
            case "grinder": CodexProgress.unlock(player, "machine_grinder"); break;
            case "assembler": CodexProgress.unlock(player, "machine_assembly"); break;
            case "tempering": CodexProgress.unlock(player, "machine_tempering"); break;
            case "salvage": CodexProgress.unlock(player, "machine_salvage"); break;
            case "rune": CodexProgress.unlock(player, "machine_rune"); break;
            case "alloy": CodexProgress.unlock(player, "machine_alloy"); break;
            case "processor": CodexProgress.unlock(player, "machine_processor"); break;
            default: break;
        }
    }

    /** Dimension discovery entries. */
    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getPlayer().world.isRemote) {
            return;
        }
        String dim = event.getTo().getLocation().getPath();
        if (dim.contains("nether")) {
            CodexProgress.unlock(event.getPlayer(), "place_nether");
        } else if (dim.contains("end")) {
            CodexProgress.unlock(event.getPlayer(), "place_end");
        } else {
            CodexProgress.unlock(event.getPlayer(), "place_overworld");
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            CodexProgress.unlock(event.getPlayer(), "place_overworld");
            BlockPos spawn = event.getPlayer().getPosition();
            CodexProgress.unlock(event.getPlayer(), "material_iron");
            if (spawn.getY() < 40) {
                CodexProgress.unlock(event.getPlayer(), "place_overworld");
            }
        }
    }
}
