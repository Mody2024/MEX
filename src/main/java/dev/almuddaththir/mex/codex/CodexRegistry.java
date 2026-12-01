package dev.almuddaththir.mex.codex;

import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.registry.MexItems;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Built-in Codex content. Every weapon family, material, machine, and progression
 * topic is registered here so the Codex is populated from real content.
 */
public final class CodexRegistry {
    private static final Map<String, CodexEntry> ENTRIES = new LinkedHashMap<>();

    static {
        // Creatures, bosses and quests are generated from their data tables so the Codex
        // can never drift from the actual content.
        for (dev.almuddaththir.mex.entity.MobArchetype archetype
                : dev.almuddaththir.mex.entity.MobArchetypes.creatures()) {
            add(new CodexEntry("creature_" + archetype.id, CodexCategory.CREATURES,
                "codex.mex.creature." + archetype.id + ".title",
                "codex.mex.creature." + archetype.id + ".body",
                new ItemStack(Items.ZOMBIE_SPAWN_EGG),
                "codex.mex.hint.encounter_creature", 0));
        }
        for (dev.almuddaththir.mex.entity.MobArchetype archetype
                : dev.almuddaththir.mex.entity.MobArchetypes.bosses()) {
            add(new CodexEntry("boss_" + archetype.id, CodexCategory.BOSSES,
                "codex.mex.boss." + archetype.id + ".title",
                "codex.mex.boss." + archetype.id + ".body",
                new ItemStack(Items.DRAGON_EGG),
                "codex.mex.hint.defeat_boss", 0));
        }
        for (dev.almuddaththir.mex.quest.Quest quest : dev.almuddaththir.mex.quest.QuestRegistry.all()) {
            add(new CodexEntry("quest_" + quest.id, CodexCategory.QUESTS,
                quest.getTitleKey(), quest.getDescriptionKey(),
                new ItemStack(Items.WRITABLE_BOOK),
                "codex.mex.hint.quest", 0));
        }
        for (WeaponFamily family : WeaponFamily.values()) {
            add(new CodexEntry("weapon_" + family.getId(), CodexCategory.WEAPONS,
                "codex.mex.weapon." + family.getId() + ".title",
                "codex.mex.weapon." + family.getId() + ".body",
                iconFor(family),
                "codex.mex.hint.craft_weapon", 0));
        }
        for (MexMaterial material : MexMaterial.values()) {
            String iconId = material.getId() + (isMetal(material) ? "_ingot" : "");
            add(new CodexEntry("material_" + material.getId(), CodexCategory.MATERIALS,
                "codex.mex.material." + material.getId() + ".title",
                "codex.mex.material." + material.getId() + ".body",
                new ItemStack(iconForMaterial(material, iconId)),
                "codex.mex.hint.obtain_material", 0));
        }
        add(new CodexEntry("machine_foundry", CodexCategory.MACHINES,
            "codex.mex.machine.foundry.title", "codex.mex.machine.foundry.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.FOUNDRY.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_grinder", CodexCategory.MACHINES,
            "codex.mex.machine.grinder.title", "codex.mex.machine.grinder.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.GRINDER.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_assembly", CodexCategory.MACHINES,
            "codex.mex.machine.assembly.title", "codex.mex.machine.assembly.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.ASSEMBLER.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_tempering", CodexCategory.MACHINES,
            "codex.mex.machine.tempering.title", "codex.mex.machine.tempering.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.TEMPERING.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_salvage", CodexCategory.MACHINES,
            "codex.mex.machine.salvage.title", "codex.mex.machine.salvage.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.SALVAGE.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_rune", CodexCategory.MACHINES,
            "codex.mex.machine.rune.title", "codex.mex.machine.rune.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.RUNE.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_alloy", CodexCategory.MACHINES,
            "codex.mex.machine.alloy.title", "codex.mex.machine.alloy.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.ALLOY.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_dummy", CodexCategory.MACHINES,
            "codex.mex.machine.dummy.title", "codex.mex.machine.dummy.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.DUMMY.get()),
            "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_upgrades", CodexCategory.MACHINES,
            "codex.mex.machine.upgrades.title", "codex.mex.machine.upgrades.body",
            new ItemStack(MexItems.MACHINE_UPGRADES.get("speed_coil").get()),
            "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("machine_processor", CodexCategory.MACHINES,
            "codex.mex.machine.processor.title", "codex.mex.machine.processor.body",
            new ItemStack(dev.almuddaththir.mex.registry.MexBlocks.PROCESSOR.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("weapon_mastery", CodexCategory.WEAPONS,
            "codex.mex.weapon.mastery.title", "codex.mex.weapon.mastery.body",
            new ItemStack(Items.NETHER_STAR), "codex.mex.hint.mastery", 0));
        add(new CodexEntry("companion_vaultling", CodexCategory.COMPANIONS,
            "codex.mex.companion.vaultling.title", "codex.mex.companion.vaultling.body",
            new ItemStack(MexItems.VAULT_CORE.get()), "codex.mex.hint.build_machine", 0));
        add(new CodexEntry("traverse_rig", CodexCategory.COMPANIONS,
            "codex.mex.companion.traverse_rig.title", "codex.mex.companion.traverse_rig.body",
            new ItemStack(MexItems.TRAVERSE_RIG.get()), "codex.mex.hint.craft_rig", 0));
        add(new CodexEntry("quest_first_forge", CodexCategory.QUESTS,
            "codex.mex.quest.first_forge.title", "codex.mex.quest.first_forge.body",
            new ItemStack(Items.IRON_INGOT), "codex.mex.hint.quest", 0));
        add(new CodexEntry("quest_lunge", CodexCategory.QUESTS,
            "codex.mex.quest.lunge.title", "codex.mex.quest.lunge.body",
            new ItemStack(Items.ENCHANTED_BOOK), "codex.mex.hint.quest", 0));
        add(new CodexEntry("place_overworld", CodexCategory.PLACES,
            "codex.mex.place.overworld.title", "codex.mex.place.overworld.body",
            new ItemStack(Items.GRASS_BLOCK), "codex.mex.hint.explore", 0));
        add(new CodexEntry("place_nether", CodexCategory.PLACES,
            "codex.mex.place.nether.title", "codex.mex.place.nether.body",
            new ItemStack(Items.NETHERRACK), "codex.mex.hint.explore", 0));
        add(new CodexEntry("place_end", CodexCategory.PLACES,
            "codex.mex.place.end.title", "codex.mex.place.end.body",
            new ItemStack(Items.END_STONE), "codex.mex.hint.explore", 0));
    }

    private static boolean isMetal(MexMaterial material) {
        switch (material) {
            case COPPER:
            case BRONZE:
            case IRON:
            case GOLD:
            case STEEL:
            case NETHERITE:
            case AETHER:
                return true;
            default:
                return false;
        }
    }

    private static Item iconForMaterial(MexMaterial material, String id) {
        switch (material) {
            case IRON: return Items.IRON_INGOT;
            case GOLD: return Items.GOLD_INGOT;
            case DIAMOND: return Items.DIAMOND;
            case NETHERITE: return Items.NETHERITE_INGOT;
            case WOOD: return Items.OAK_PLANKS;
            case FLINT: return Items.FLINT;
            case STONE: return Items.COBBLESTONE;
            default: {
                Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS
                    .getValue(new net.minecraft.util.ResourceLocation("mex", id));
                return item == null ? Items.IRON_INGOT : item;
            }
        }
    }

    private static ItemStack iconFor(WeaponFamily family) {
        dev.almuddaththir.mex.registry.MexItems.ITEMS.getEntries();
        net.minecraft.item.Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS
            .getValue(new net.minecraft.util.ResourceLocation("mex", "iron_" + family.getId()));
        return new ItemStack(item == null ? Items.IRON_SWORD : item);
    }

    private static void add(CodexEntry entry) {
        ENTRIES.put(entry.getId(), entry);
    }

    public static Map<String, CodexEntry> all() {
        return Collections.unmodifiableMap(ENTRIES);
    }

    public static List<CodexEntry> byCategory(CodexCategory category) {
        List<CodexEntry> out = new ArrayList<>();
        for (CodexEntry entry : ENTRIES.values()) {
            if (entry.getCategory() == category) {
                out.add(entry);
            }
        }
        return out;
    }

    public static CodexEntry get(String id) {
        return ENTRIES.get(id);
    }

    /** Number of entries, used for progress display. */
    public static int size() {
        return ENTRIES.size();
    }

    private CodexRegistry() {
    }
}
