package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.registry.MexItems;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Built-in recipes for every MEX machine. Recipes are plain objects (not JSON) so
 * they can be composed from the material matrix without hundreds of resource files,
 * while still being fully data-driven at runtime.
 */
public final class MachineRecipes {
    public static final String FOUNDRY = "foundry";
    public static final String GRINDER = "grinder";
    public static final String ASSEMBLY = "assembly";
    public static final String TEMPERING = "tempering";
    public static final String SALVAGE = "salvage";
    public static final String RUNE = "rune";
    public static final String ALLOY = "alloy";
    public static final String PROCESSOR = "processor";

    private static final List<MachineRecipeType> FOUNDRY_RECIPES = new ArrayList<>();
    private static final List<MachineRecipeType> GRINDER_RECIPES = new ArrayList<>();
    private static final List<MachineRecipeType> TEMPERING_RECIPES = new ArrayList<>();
    private static final List<MachineRecipeType> ALLOY_RECIPES = new ArrayList<>();
    private static final List<MachineRecipeType> PROCESSOR_RECIPES = new ArrayList<>();
    private static final List<MachineRecipeType> SALVAGE_RECIPES = new ArrayList<>();
    private static boolean initialised = false;

    public static void init() {
        if (initialised) {
            return;
        }
        initialised = true;
        ItemStack copper = new ItemStack(MexItems.COPPER_INGOT.get());
        ItemStack bronze = new ItemStack(MexItems.BRONZE_INGOT.get());
        ItemStack steel = new ItemStack(MexItems.STEEL_INGOT.get());
        ItemStack slag = new ItemStack(MexItems.SLAG.get());

        // Foundry: raw copper -> copper ingot, iron -> steel (with coke).
        FOUNDRY_RECIPES.add(new MachineRecipeType("copper_ingot",
            new ItemStack(MexItems.RAW_COPPER.get()), ItemStack.EMPTY, copper.copy(),
            160, MachineHeat.WARMING, 20, 70, 0.4F));
        FOUNDRY_RECIPES.add(new MachineRecipeType("steel_ingot",
            new ItemStack(Items.IRON_INGOT), new ItemStack(MexItems.COKE.get()), steel.copy(),
            320, MachineHeat.OPTIMAL, 30, 85, 1.0F));
        FOUNDRY_RECIPES.add(new MachineRecipeType("bronze_ingot",
            new ItemStack(MexItems.COPPER_INGOT.get()), new ItemStack(MexItems.TIN_INGOT.get()),
            bronze.copy(), 240, MachineHeat.OPTIMAL, 25, 80, 0.7F));
        FOUNDRY_RECIPES.add(new MachineRecipeType("flint_shard",
            new ItemStack(Items.FLINT), ItemStack.EMPTY, new ItemStack(MexItems.FLINT_SHARD.get(), 2),
            100, MachineHeat.WARMING, 10, 60, 0.2F));

        // Grinder: rough weapons/blocks into parts and dust.
        // One head recipe per craftable metal, so every weapon material on the roster can
        // actually be produced. Before this only iron and steel heads existed, which silently
        // capped the whole 11-material weapon matrix at two metals.
        for (MexMaterial material : MexItems.CRAFTABLE_MATERIALS) {
            ItemStack headMetal = metalFor(material);
            if (headMetal.isEmpty()) {
                continue;
            }
            int ticks = 120 + Math.round(40.0F * material.getDurabilityFactor());
            int quality = 18 + Math.round(6.0F * material.getDamageFactor());
            GRINDER_RECIPES.add(new MachineRecipeType("weapon_head_" + material.getId(),
                headMetal, new ItemStack(Items.FLINT),
                new ItemStack(MexItems.WEAPON_HEAD.get()), ticks, MachineHeat.COLD,
                quality, Math.min(95, quality + 55), 0.4F + 0.03F * material.ordinal()));
        }
        GRINDER_RECIPES.add(new MachineRecipeType("weapon_shaft_wood",
            new ItemStack(Items.OAK_PLANKS, 2), ItemStack.EMPTY,
            new ItemStack(MexItems.WEAPON_SHAFT.get()), 100, MachineHeat.COLD, 15, 65, 0.2F));
        GRINDER_RECIPES.add(new MachineRecipeType("weapon_grip_leather",
            new ItemStack(Items.LEATHER), ItemStack.EMPTY,
            new ItemStack(MexItems.WEAPON_GRIP.get()), 80, MachineHeat.COLD, 15, 70, 0.2F));

        // Tempering has no table recipe: TileTempering owns a bespoke weapon+catalyst+fuel
        // process (see WeaponUpgrade). The empty "temper_any" entry that used to sit here
        // could never match an input and made the machine look functional while doing nothing.

        // Alloy smelter: combines metals.
        ALLOY_RECIPES.add(new MachineRecipeType("bronze",
            new ItemStack(MexItems.COPPER_INGOT.get(), 3), new ItemStack(MexItems.TIN_INGOT.get()),
            bronze.copy(), 300, MachineHeat.OPTIMAL, 30, 90, 1.0F));
        ALLOY_RECIPES.add(new MachineRecipeType("steel",
            new ItemStack(Items.IRON_INGOT, 2), new ItemStack(MexItems.COKE.get(), 2),
            steel.copy(), 400, MachineHeat.OPTIMAL, 35, 95, 1.4F));

        // Processor: coke from coal, slag recovery, nuggets.
        PROCESSOR_RECIPES.add(new MachineRecipeType("coke",
            new ItemStack(Items.COAL, 2), ItemStack.EMPTY, new ItemStack(MexItems.COKE.get()),
            240, MachineHeat.HOT, 10, 60, 0.3F));
        PROCESSOR_RECIPES.add(new MachineRecipeType("slag_from_cobble",
            new ItemStack(Items.COBBLESTONE, 2), ItemStack.EMPTY, slag.copy(),
            160, MachineHeat.OPTIMAL, 5, 40, 0.1F));
        PROCESSOR_RECIPES.add(new MachineRecipeType("copper_nugget",
            copper.copy(), ItemStack.EMPTY, new ItemStack(MexItems.COPPER_NUGGET.get(), 9),
            80, MachineHeat.COLD, 20, 60, 0.1F));

        // Salvage: recover materials from finished MEX gear.
        SALVAGE_RECIPES.add(new MachineRecipeType("salvage_iron",
            new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT),
            160, MachineHeat.COLD, 10, 50, 0.2F));
        SALVAGE_RECIPES.add(new MachineRecipeType("salvage_gold",
            new ItemStack(Items.GOLDEN_SWORD), ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT),
            120, MachineHeat.COLD, 10, 50, 0.2F));
        SALVAGE_RECIPES.add(new MachineRecipeType("salvage_diamond",
            new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, new ItemStack(Items.DIAMOND),
            240, MachineHeat.COLD, 20, 60, 0.4F));
    }

    public static List<MachineRecipeType> forMachine(String machine) {
        init();
        if (FOUNDRY.equals(machine)) {
            return FOUNDRY_RECIPES;
        }
        if (GRINDER.equals(machine)) {
            return GRINDER_RECIPES;
        }
        if (TEMPERING.equals(machine)) {
            return TEMPERING_RECIPES;
        }
        if (ALLOY.equals(machine)) {
            return ALLOY_RECIPES;
        }
        if (PROCESSOR.equals(machine)) {
            return PROCESSOR_RECIPES;
        }
        if (SALVAGE.equals(machine)) {
            return SALVAGE_RECIPES;
        }
        return MachineRecipeType.none();
    }

    public static MachineRecipeType find(String machine, ItemStack a, ItemStack b) {
        for (MachineRecipeType recipe : forMachine(machine)) {
            if (recipe.matches(a, b)) {
                return recipe;
            }
        }
        return null;
    }

    /** Quality contributed by the material of an assembled weapon head. */
    /** The ingot (or substitute) a weapon head of this material is ground from. */
    private static ItemStack metalFor(MexMaterial material) {
        switch (material) {
            case WOOD: return new ItemStack(Items.OAK_PLANKS, 2);
            case FLINT: return new ItemStack(Items.FLINT, 2);
            case STONE: return new ItemStack(Items.COBBLESTONE, 3);
            case COPPER: return new ItemStack(MexItems.COPPER_INGOT.get(), 2);
            case BRONZE: return new ItemStack(MexItems.BRONZE_INGOT.get(), 2);
            case IRON: return new ItemStack(Items.IRON_INGOT, 2);
            case GOLD: return new ItemStack(Items.GOLD_INGOT, 2);
            case STEEL: return new ItemStack(MexItems.STEEL_INGOT.get(), 2);
            case DIAMOND: return new ItemStack(Items.DIAMOND, 2);
            case NETHERITE: return new ItemStack(Items.NETHERITE_INGOT);
            case AETHER: return ItemStack.EMPTY;
            default: return ItemStack.EMPTY;
        }
    }

    public static int materialQuality(MexMaterial material) {
        switch (material) {
            case WOOD: return 20;
            case FLINT: return 30;
            case STONE: return 35;
            case COPPER: return 45;
            case BRONZE: return 55;
            case IRON: return 60;
            case GOLD: return 50;
            case STEEL: return 75;
            case DIAMOND: return 85;
            case NETHERITE: return 95;
            case AETHER: return 100;
            default: return 40;
        }
    }

    /** Recipe list for the Assembly Station, derived from the weapon matrix. */
    public static List<AssemblyRecipe> assemblyRecipes() {
        List<AssemblyRecipe> recipes = new ArrayList<>();
        for (WeaponFamily family : WeaponFamily.values()) {
            for (MexMaterial material : MexItems.CRAFTABLE_MATERIALS) {
                recipes.add(new AssemblyRecipe(family, material,
                    2 + material.ordinal() / 3, 1 + material.ordinal() / 4,
                    MachineRecipes.materialQuality(material)));
            }
        }
        return recipes;
    }

    private MachineRecipes() {
    }
}
