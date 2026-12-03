package dev.almuddaththir.mex.world.structure;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.ResourceLocation;

/**
 * Dungeon palettes and inhabitants. Each theme is a distinct place with its own look,
 * spawner archetype, boss and loot table — not a recolour of one dungeon.
 */
public enum DungeonTheme {
    CRYPT("crypt", "hollow_soldier", "hollow_king",
        Blocks.STONE_BRICKS.getDefaultState(), Blocks.CRACKED_STONE_BRICKS.getDefaultState(),
        Blocks.CHISELED_STONE_BRICKS.getDefaultState(), "chests/mex_crypt"),
    FORGE("forge", "iron_husk", "ironbound_warden",
        Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(), Blocks.POLISHED_BLACKSTONE.getDefaultState(),
        Blocks.MAGMA_BLOCK.getDefaultState(), "chests/mex_forge"),
    HIVE("hive", "cave_leaper", "broodmother",
        Blocks.RED_NETHER_BRICKS.getDefaultState(), Blocks.NETHER_BRICKS.getDefaultState(),
        Blocks.SHROOMLIGHT.getDefaultState(), "chests/mex_hive"),
    ROOTWAY("rootway", "thorn_beast", "rootbound",
        Blocks.DARK_OAK_PLANKS.getDefaultState(), Blocks.DARK_OAK_LOG.getDefaultState(),
        Blocks.MOSSY_COBBLESTONE.getDefaultState(), "chests/mex_rootway"),
    ASHFORGE("ashforge", "ashfiend", "ashen_tyrant",
        Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(), Blocks.BASALT.getDefaultState(),
        Blocks.MAGMA_BLOCK.getDefaultState(), "chests/mex_ashforge"),
    CRYSTAL("crystal", "crystal_crawler", "crystal_devourer",
        Blocks.PRISMARINE_BRICKS.getDefaultState(), Blocks.DARK_PRISMARINE.getDefaultState(),
        Blocks.SEA_LANTERN.getDefaultState(), "chests/mex_crystal"),
    DROWNED("drowned", "grave_knight", "drowned_sovereign",
        Blocks.PRISMARINE_BRICKS.getDefaultState(), Blocks.PRISMARINE.getDefaultState(),
        Blocks.SEA_LANTERN.getDefaultState(), "chests/mex_drowned"),
    RIFT("rift", "rift_wraith", "rift_monarch",
        Blocks.OBSIDIAN.getDefaultState(), Blocks.CRYING_OBSIDIAN.getDefaultState(),
        Blocks.END_ROD.getDefaultState(), "chests/mex_rift"),
    // The rift theme above is End-only, which left rift_guardian unreachable; this
    // cavern variant carries that boss family into the overworld depths.
    RIFT_CAVERN("rift_cavern", "voidling", "rift_guardian",
        Blocks.OBSIDIAN.getDefaultState(), Blocks.BLACKSTONE.getDefaultState(),
        Blocks.END_ROD.getDefaultState(), "chests/mex_rift"),
    // Astral Engine has no other dungeon or altar path; the crystal caverns suit it.
    ASTRA("astral", "crystal_crawler", "astral_engine",
        Blocks.POLISHED_DIORITE.getDefaultState(), Blocks.DIORITE.getDefaultState(),
        Blocks.SEA_LANTERN.getDefaultState(), "chests/mex_crystal"),
    MASTERWORK("masterwork", "forge_sentinel", "the_first_smith",
        Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(), Blocks.BLACKSTONE.getDefaultState(),
        Blocks.GOLD_BLOCK.getDefaultState(), "chests/mex_masterwork");

    private final String id;
    private final String spawnerArchetype;
    private final String bossArchetype;
    private final BlockState wall;
    private final BlockState floor;
    private final BlockState accent;
    private final String lootPath;

    DungeonTheme(String id, String spawnerArchetype, String bossArchetype,
                 BlockState wall, BlockState floor, BlockState accent, String lootPath) {
        this.id = id;
        this.spawnerArchetype = spawnerArchetype;
        this.bossArchetype = bossArchetype;
        this.wall = wall;
        this.floor = floor;
        this.accent = accent;
        this.lootPath = lootPath;
    }

    public String getId() {
        return id;
    }

    public String spawnerArchetype() {
        return spawnerArchetype;
    }

    public String bossArchetype() {
        return bossArchetype;
    }

    public BlockState wallState() {
        return wall;
    }

    public BlockState floorState() {
        return floor;
    }

    public BlockState accentState() {
        return accent;
    }

    public ResourceLocation lootTable() {
        return new ResourceLocation("mex", lootPath);
    }

    /**
     * Higher-tier table for the great hall and boss arena. It keeps the rare-and-progression
     * pools and drops the starter-material pool, so later chests are worth the fight.
     */
    public ResourceLocation eliteLootTable() {
        return new ResourceLocation("mex", lootPath + "_elite");
    }

    public String getPlaceKey() {
        return "codex.mex.place." + id + ".title";
    }
}
