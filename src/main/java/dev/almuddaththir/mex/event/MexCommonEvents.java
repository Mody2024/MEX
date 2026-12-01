package dev.almuddaththir.mex.event;

import dev.almuddaththir.mex.codex.CodexProgress;
import dev.almuddaththir.mex.item.MexMeleeWeaponItem;
import dev.almuddaththir.mex.registry.MexItems;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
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
        if (dev.almuddaththir.mex.util.WeaponUtil.isResolvingStrike()) {
            // This event was caused by MEX applying its own damage: let it through
            // untouched instead of resolving a second strike inside the first.
            return;
        }
        if (!(event.getSource().getTrueSource() instanceof PlayerEntity)) {
            return;
        }
        PlayerEntity player = (PlayerEntity) event.getSource().getTrueSource();
        if (player.world.isRemote) {
            return;
        }
        if (!dev.almuddaththir.mex.MexConfig.COMMON.weaponDurability.get()
            && player.getHeldItemMainhand().getItem() instanceof MexMeleeWeaponItem) {
            // Durability disabled in config: the strike still resolves, it just does not wear.
            player.getHeldItemMainhand().setDamage(0);
        }
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof MexMeleeWeaponItem)) {
            return;
        }
        LivingEntity target = event.getEntityLiving();
        MexMeleeWeaponItem weapon = (MexMeleeWeaponItem) stack.getItem();
        // The entity vanilla actually aimed at is passed in as a fallback so a swing
        // never silently does nothing when it lands just outside the weapon's arc.
        MexMeleeWeaponItem.StrikeOutcome outcome = weapon.performStrike(player, player.world,
            stack, 0.55F, true, event.getEntityLiving());
        if (outcome.hit) {
            player.getCooldownTracker().setCooldown(weapon, outcome.cooldown);
            if (outcome.damagedItem) {
                stack.damageItem(1, player, e -> e.sendBreakAnimation(
                    net.minecraft.inventory.EquipmentSlotType.MAINHAND));
            }
            CodexProgress.unlock(player, "weapon_" + weapon.getFamily().getId());
        }
        // Dual wielding: a one-handed MEX weapon in the off hand follows up.
        ItemStack offHand = player.getHeldItemOffhand();
        if (offHand.getItem() instanceof MexMeleeWeaponItem && !weapon.getFamily().isTwoHanded()) {
            MexMeleeWeaponItem offWeapon = (MexMeleeWeaponItem) offHand.getItem();
            MexMeleeWeaponItem.StrikeOutcome off = offWeapon.performOffHandStrike(
                player, player.world, offHand, event.getEntityLiving());
            if (off.hit) {
                player.getCooldownTracker().setCooldown(offWeapon, off.cooldown);
                CodexProgress.unlock(player, "weapon_" + offWeapon.getFamily().getId());
            }
        }
        // The vanilla application is replaced by the MEX resolution above.
        event.setCanceled(true);
    }

    /**
     * Left-clicking the Combat Testing Dummy with a MEX weapon strikes the dummy instead of
     * starting to break it, so every weapon can be measured with a plain swing. Sneak to mine
     * the block normally. The event is fired on both sides and must be cancelled on both: the
     * client otherwise keeps cracking the block locally after the server refused the break.
     */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        PlayerEntity player = event.getPlayer();
        if (player.isSneaking() || player.world.getBlockState(event.getPos()).getBlock()
            != dev.almuddaththir.mex.registry.MexBlocks.DUMMY.get()) {
            return;
        }
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof MexMeleeWeaponItem)) {
            return;
        }
        event.setCanceled(true);
        if (player.world.isRemote) {
            return;
        }
        MexMeleeWeaponItem weapon = (MexMeleeWeaponItem) stack.getItem();
        if (player.getCooldownTracker().hasCooldown(weapon)) {
            return;
        }
        // A swing on the block counts as a swing attack (charge floor 0.35); the dummy is
        // found by the strike's own cone, which the crosshair is inside when a block is clicked.
        MexMeleeWeaponItem.StrikeOutcome outcome = weapon.performStrike(player, player.world,
            stack, 0.55F, true);
        player.getCooldownTracker().setCooldown(weapon, outcome.cooldown);
        if (outcome.damagedItem) {
            stack.damageItem(1, player, e -> e.sendBreakAnimation(
                net.minecraft.inventory.EquipmentSlotType.MAINHAND));
        }
        player.swing(net.minecraft.util.Hand.MAIN_HAND, true);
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
        dev.almuddaththir.mex.quest.QuestManager.progress(event.getPlayer(),
            dev.almuddaththir.mex.quest.Quest.ObjectiveType.CRAFT, path, stack.getCount());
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

    /** Kill credit: quests, Codex encyclopedia and boss bounties. */
    @SubscribeEvent
    public static void onLivingDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntityLiving().world.isRemote) {
            return;
        }
        if (!(event.getSource().getTrueSource() instanceof ServerPlayerEntity)) {
            return;
        }
        ServerPlayerEntity player = (ServerPlayerEntity) event.getSource().getTrueSource();
        if (!(event.getEntityLiving() instanceof dev.almuddaththir.mex.entity.MexCreatureEntity)) {
            return;
        }
        dev.almuddaththir.mex.entity.MexCreatureEntity creature =
            (dev.almuddaththir.mex.entity.MexCreatureEntity) event.getEntityLiving();
        String id = creature.getArchetypeId();
        dev.almuddaththir.mex.quest.QuestManager.progress(player,
            dev.almuddaththir.mex.quest.Quest.ObjectiveType.KILL, id, 1);
        CodexProgress.unlock(player, "creature_" + id);
        // Kills with a MEX weapon teach that weapon line fastest.
        if (player.getHeldItemMainhand().getItem() instanceof MexMeleeWeaponItem) {
            dev.almuddaththir.mex.weapon.WeaponMastery.award(player,
                ((MexMeleeWeaponItem) player.getHeldItemMainhand().getItem()).getFamily(),
                dev.almuddaththir.mex.entity.BossArchetypes.isBoss(id) ? 60 : 12);
        }
        if (dev.almuddaththir.mex.entity.BossArchetypes.isBoss(id)) {
            dev.almuddaththir.mex.quest.QuestManager.progress(player,
                dev.almuddaththir.mex.quest.Quest.ObjectiveType.BOSS, id, 1);
            CodexProgress.unlock(player, "boss_" + id);
            dev.almuddaththir.mex.weapon.LegendaryLoot.award(player, id);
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
            case "dummy": CodexProgress.unlock(player, "machine_dummy"); break;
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

    /**
     * Adds MEX creatures to biome spawn lists. Additive only: weights are modest so vanilla
     * spawn balance is preserved, and each dimension gets only its own themed creatures.
     */
    @SubscribeEvent
    public static void onBiomeLoading(net.minecraftforge.event.world.BiomeLoadingEvent event) {
        net.minecraft.util.ResourceLocation name = event.getName();
        if (name == null) {
            return;
        }
        String path = name.getPath();
        String namespace = name.getNamespace();
        boolean nether = "minecraft".equals(namespace) && path.contains("nether")
            || path.contains("basalt") || path.contains("crimson") || path.contains("warped")
            || path.contains("soul_sand");
        boolean end = "minecraft".equals(namespace) && (path.contains("end") || path.contains("void"));
        dev.almuddaththir.mex.world.MexWorldGen.decorate(event);
        if (!dev.almuddaththir.mex.MexConfig.COMMON.spawnCreatures.get()
            || dev.almuddaththir.mex.MexConfig.COMMON.creatureSpawnWeight.get() <= 0) {
            return;
        }
        net.minecraftforge.common.world.MobSpawnInfoBuilder spawns = event.getSpawns();
        if (end) {
            add(spawns, "voidling", 18, 1, 2);
            add(spawns, "rift_wraith", 12, 1, 2);
            add(spawns, "end_stalker", 10, 1, 1);
            add(spawns, "void_manta", 8, 1, 1);
        } else if (nether) {
            add(spawns, "ash_walker", 20, 1, 3);
            add(spawns, "ashfiend", 8, 1, 1);
            add(spawns, "obsidian_brute", 6, 1, 1);
        } else {
            add(spawns, "hollow_soldier", 12, 1, 3);
            add(spawns, "crypt_archer", 8, 1, 2);
            add(spawns, "blight_wolf", 10, 1, 3);
            add(spawns, "bandit", 8, 1, 2);
            add(spawns, "relic_hunter", 5, 1, 1);
            add(spawns, "thorn_beast", 5, 1, 2);
            add(spawns, "burrower", 6, 1, 2);
            add(spawns, "cave_leaper", 6, 1, 3);
            add(spawns, "crystal_crawler", 4, 1, 2);
            add(spawns, "gear_hound", 4, 1, 2);
            add(spawns, "iron_husk", 5, 1, 2);
            add(spawns, "grave_knight", 4, 1, 1);
            add(spawns, "rust_golem", 3, 1, 1);
            add(spawns, "tunnel_stalker", 4, 1, 1);
        }
    }

    private static void add(net.minecraftforge.common.world.MobSpawnInfoBuilder spawns, String id, int weight,
                            int min, int max) {
        net.minecraft.entity.EntityType<dev.almuddaththir.mex.entity.MexCreatureEntity> type =
            dev.almuddaththir.mex.registry.MexCreatures.type(id);
        if (type != null) {
            weight = Math.max(1, weight * dev.almuddaththir.mex.MexConfig.COMMON.creatureSpawnWeight.get());
            java.util.List<net.minecraft.world.biome.MobSpawnInfo.Spawners> list =
                spawns.getSpawner(net.minecraft.entity.EntityClassification.MONSTER);
            if (list != null) {
                list.add(new net.minecraft.world.biome.MobSpawnInfo.Spawners(type, weight, min, max));
            }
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
