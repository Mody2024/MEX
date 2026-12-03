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
    // Prevent MEX's own damage events from recursively resolving another MEX strike.
    private static final ThreadLocal<Boolean> RESOLVING_MEX_STRIKE =
        ThreadLocal.withInitial(() -> Boolean.FALSE);

    private MexCommonEvents() {
    }

    /** Intercepts melee damage so MEX weapons resolve their own strike once. */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (Boolean.TRUE.equals(RESOLVING_MEX_STRIKE.get())) {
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
        if (event.getAmount() > 0.0F && target instanceof PlayerEntity) {
            float damage = TileDummy.intercept(target, event.getAmount());
            if (damage <= 0.0F) {
                event.setCanceled(true);
                return;
            }
        }
        MexMeleeWeaponItem weapon = (MexMeleeWeaponItem) stack.getItem();
        RESOLVING_MEX_STRIKE.set(Boolean.TRUE);
        try {
            // A vanilla swing carries no charge; MEX derives charge from how long the weapon
            // has been ready, so a patient player gets a real thrust instead of a fixed 55 %
            // and a spammer gets a weak tap. performStrike applies its own cooldown guard.
            float swingCharge = (float) Math.max(0.0D, Math.min(1.0D,
                (player.getCooledAttackStrength(0.5F) - 0.55D) / 0.45D));
            MexMeleeWeaponItem.StrikeOutcome outcome = weapon.performStrike(player, player.world,
                stack, swingCharge, true);
            if (outcome.hit) {
                player.getCooldownTracker().setCooldown(weapon, outcome.cooldown);
                if (outcome.damagedItem) {
                    stack.damageItem(1, player, e -> e.sendBreakAnimation(
                        net.minecraft.inventory.EquipmentSlotType.MAINHAND));
                }
                CodexProgress.unlock(player, "weapon_" + weapon.getFamily().getId());
            }
        } finally {
            RESOLVING_MEX_STRIKE.remove();
        }
        // The vanilla application is replaced by the MEX resolution above.
        event.setCanceled(true);
    }

    /** Records player damage times for the Counter enchantment. */
    @SubscribeEvent
    public static void onPlayerHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntityLiving() instanceof ServerPlayerEntity
                && !event.getEntityLiving().world.isRemote) {
            dev.almuddaththir.mex.util.HurtTracker.record(
                (ServerPlayerEntity) event.getEntityLiving(),
                event.getEntityLiving().world.getGameTime());
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getPlayer().world.isRemote) {
            return;
        }
        // Credit the family actually swung. This used to unlock "weapon_spear" for every
        // attack with any item, including a pickaxe, which made the Codex meaningless.
        ItemStack held = event.getPlayer().getHeldItemMainhand();
        if (held.getItem() instanceof MexMeleeWeaponItem) {
            String family = ((MexMeleeWeaponItem) held.getItem()).getFamily().getId();
            CodexProgress.unlock(event.getPlayer(), "weapon_" + family);
        }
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
        if (event.getEntityLiving().world.isRemote
                || !(event.getEntityLiving() instanceof dev.almuddaththir.mex.entity.MexCreatureEntity)) {
            return;
        }
        dev.almuddaththir.mex.entity.MexCreatureEntity creature =
            (dev.almuddaththir.mex.entity.MexCreatureEntity) event.getEntityLiving();
        String id = creature.getArchetypeId();
        ServerPlayerEntity killer = event.getSource().getTrueSource() instanceof ServerPlayerEntity
            ? (ServerPlayerEntity) event.getSource().getTrueSource() : null;

        if (killer != null) {
            dev.almuddaththir.mex.quest.QuestManager.progress(killer,
                dev.almuddaththir.mex.quest.Quest.ObjectiveType.KILL, id, 1);
            CodexProgress.unlock(killer, "creature_" + id);
        }

        if (dev.almuddaththir.mex.entity.BossArchetypes.isBoss(id)) {
            java.util.Set<ServerPlayerEntity> recipients = new java.util.LinkedHashSet<>();
            if (creature instanceof dev.almuddaththir.mex.entity.BossEntity) {
                dev.almuddaththir.mex.entity.BossEntity boss =
                    (dev.almuddaththir.mex.entity.BossEntity) creature;
                for (java.util.UUID contributorId : boss.getContributors()) {
                    net.minecraft.entity.player.PlayerEntity participant =
                        creature.world.getPlayerByUuid(contributorId);
                    if (participant instanceof ServerPlayerEntity) {
                        recipients.add((ServerPlayerEntity) participant);
                    }
                }
            }
            if (killer != null) recipients.add(killer);
            for (ServerPlayerEntity participant : recipients) {
                dev.almuddaththir.mex.quest.QuestManager.progress(participant,
                    dev.almuddaththir.mex.quest.Quest.ObjectiveType.BOSS, id, 1);
                CodexProgress.unlock(participant, "boss_" + id);
                dev.almuddaththir.mex.weapon.LegendaryLoot.award(participant, id);
            }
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

    /**
     * Discovering a dungeon unlocks its Codex entry.
     *
     * <p>Dungeons are underground and there is no structure-locator integration, so a player
     * standing inside one is the reliable signal. The check runs on a slow tick and costs a
     * resource-location compare per loaded theme, never a world scan.</p>
     */
    @SubscribeEvent
    public static void onPlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END
                || !(event.player instanceof ServerPlayerEntity)
                || event.player.ticksExisted % 40 != 0
                || event.player.world.isRemote) {
            return;
        }
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        String dimension = player.world.getDimensionKey().getLocation().getPath();
        dev.almuddaththir.mex.codex.CodexProgress progress =
            dev.almuddaththir.mex.codex.CodexProgress.get(player);
        for (dev.almuddaththir.mex.world.structure.DungeonTheme theme
                : dev.almuddaththir.mex.world.structure.DungeonTheme.values()) {
            String id = "place_" + theme.getId();
            if (progress.isUnlocked(id) || !isInsideDungeon(player, theme, dimension)) {
                continue;
            }
            dev.almuddaththir.mex.codex.CodexProgress.unlock(player, id);
        }
    }

    /**
     * A dungeon is "found" when the player stands under that theme's own ceiling block.
     *
     * <p>Every room and corridor is roofed with the theme's {@code ceilingState()}, so the
     * block directly overhead is a precise signal that costs three block lookups instead of a
     * world scan — and it cannot be confused with the wall or accent material, which the
     * player can also build with. The dimension and depth checks keep the same block from
     * matching a player's own build in the open.</p>
     */
    private static boolean isInsideDungeon(ServerPlayerEntity player,
            dev.almuddaththir.mex.world.structure.DungeonTheme theme, String dimension) {
        if (!theme.getDimension().equals(dimension)) {
            return false;
        }
        net.minecraft.util.math.BlockPos origin = player.getPosition();
        // Dungeons are generated between y = 0 and 44 inside solid rock, so a player who can
        // see the sky is not in one. (This test used to be inverted, which made the entry
        // unlock only when standing in the open — the one place a dungeon never is.)
        if (origin.getY() > 60 || player.world.canSeeSky(origin)) {
            return false;
        }
        net.minecraft.block.Block ceiling = theme.ceilingState().getBlock();
        // Walk up through the air above the player to the first solid block: a dungeon ceiling
        // is 5-8 blocks up depending on the room, and the first solid block above a player in a
        // corridor is always that corridor's roof.
        for (int up = 1; up <= 8; up++) {
            net.minecraft.block.BlockState state = player.world.getBlockState(origin.up(up));
            if (state.getBlock() == ceiling) {
                return true;
            }
            if (state.getMaterial() != net.minecraft.block.material.Material.AIR) {
                return false;
            }
        }
        return false;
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
            // Seed the client Codex cache; persistent NBT never crosses to the client.
            dev.almuddaththir.mex.net.MexNetwork.sendCodexSync((ServerPlayerEntity) event.getPlayer());
            CodexProgress.unlock(event.getPlayer(), "place_overworld");
            BlockPos spawn = event.getPlayer().getPosition();
            CodexProgress.unlock(event.getPlayer(), "material_iron");
            if (spawn.getY() < 40) {
                CodexProgress.unlock(event.getPlayer(), "place_overworld");
            }
        }
    }
}
