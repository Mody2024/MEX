package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.registry.MexItems;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.Item;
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
    private static final List<MachineRecipeType> RUNE_RECIPES = new ArrayList<>();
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
        GRINDER_RECIPES.add(new MachineRecipeType("weapon_head_iron",
            new ItemStack(Items.IRON_INGOT), new ItemStack(Items.FLINT),
            new ItemStack(MexItems.WEAPON_HEAD.get()), 200, MachineHeat.COLD, 20, 75, 0.5F));
        GRINDER_RECIPES.add(new MachineRecipeType("weapon_head_steel",
            steel.copy(), new ItemStack(Items.FLINT),
            new ItemStack(MexItems.WEAPON_HEAD.get()), 260, MachineHeat.COLD, 35, 90, 0.8F));
        GRINDER_RECIPES.add(new MachineRecipeType("weapon_shaft_wood",
            new ItemStack(Items.OAK_PLANKS, 2), ItemStack.EMPTY,
            new ItemStack(MexItems.WEAPON_SHAFT.get()), 100, MachineHeat.COLD, 15, 65, 0.2F));
        GRINDER_RECIPES.add(new MachineRecipeType("weapon_grip_leather",
            new ItemStack(Items.LEATHER), ItemStack.EMPTY,
            new ItemStack(MexItems.WEAPON_GRIP.get()), 80, MachineHeat.COLD, 15, 70, 0.2F));

        // Tempering: heats any damageable item to raise (or ruin) its MEX quality.
        // The base quality is the item's own, so tempering compounds instead of resetting.
        TEMPERING_RECIPES.add(MachineRecipeType.ofPredicate("temper",
            ItemStack::isDamageable, ItemStack.EMPTY, 200, MachineHeat.OPTIMAL, 1, 100, 1.2F,
            MachineRecipes::temper));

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
        // Any MEX weapon, of any family and material, breaks back down into its metal.
        SALVAGE_RECIPES.add(MachineRecipeType.ofPredicate("salvage_mex",
            MachineRecipes::isMexWeapon, ItemStack.EMPTY, 160, MachineHeat.COLD, 10, 50, 0.25F,
            MachineRecipes::salvageMexWeapon));

        // Rune Engraver: etches one lasting rune into a MEX weapon. The catalyst picks
        // the rune, the heat band decides how strong the engraving turns out.
        RUNE_RECIPES.add(runeRecipe("ember", new ItemStack(Items.BLAZE_POWDER, 2), 260, MachineHeat.OPTIMAL));
        RUNE_RECIPES.add(runeRecipe("frost", new ItemStack(Items.PACKED_ICE, 2), 260, MachineHeat.OPTIMAL));
        RUNE_RECIPES.add(runeRecipe("storm", new ItemStack(Items.DIAMOND), 400, MachineHeat.HOT));
    }

    private static MachineRecipeType runeRecipe(String rune, ItemStack catalyst, int ticks, int band) {
        return MachineRecipeType.ofPredicate("rune_" + rune, MachineRecipes::isMexWeapon, catalyst,
            ticks, band, 40, 100, 1.0F, (input, quality) -> engraveRune(input, rune, quality));
    }

    private static boolean isMexWeapon(ItemStack stack) {
        return !stack.isEmpty()
            && stack.getItem() instanceof dev.almuddaththir.mex.item.MexMeleeWeaponItem;
    }

    /** Tempering result: same item, quality raised by the heat roll and partly repaired. */
    private static ItemStack temper(ItemStack input, int quality) {
        ItemStack out = input.copy();
        net.minecraft.nbt.CompoundNBT tag = out.getOrCreateTag();
        tag.putInt("MexQuality", Math.max(1, Math.min(100, quality)));
        tag.putBoolean("MexTempered", true);
        if (out.getMaxDamage() > 0) {
            float factor = 0.55F + 0.45F * (quality / 100.0F);
            out.setDamage(Math.max(0, (int) (out.getMaxDamage() * (1.0F - factor))));
        }
        return out;
    }

    /** Engraving result: the weapon keeps everything and gains one rune. */
    private static ItemStack engraveRune(ItemStack input, String rune, int quality) {
        ItemStack out = input.copy();
        net.minecraft.nbt.CompoundNBT tag = out.getOrCreateTag();
        tag.putString("MexRune", rune);
        tag.putInt("MexRuneQuality", Math.max(1, Math.min(100, quality)));
        return out;
    }

    /** Salvage result: the weapon's own metal, doubled for high-quality work. */
    private static ItemStack salvageMexWeapon(ItemStack input, int quality) {
        net.minecraft.util.ResourceLocation name = input.getItem().getRegistryName();
        String path = name == null ? "" : name.getPath();
        MexMaterial material = MexMaterial.WOOD;
        for (MexMaterial candidate : MexMaterial.values()) {
            if (path.startsWith(candidate.getId() + "_")) {
                material = candidate;
                break;
            }
        }
        Item result = salvageItemFor(material);
        return result == Items.AIR ? ItemStack.EMPTY : new ItemStack(result, quality >= 70 ? 2 : 1);
    }

    private static Item salvageItemFor(MexMaterial material) {
        switch (material) {
            case WOOD: return Items.OAK_PLANKS;
            case FLINT: return Items.FLINT;
            case STONE: return Items.COBBLESTONE;
            case COPPER: return MexItems.COPPER_INGOT.get();
            case BRONZE: return MexItems.BRONZE_INGOT.get();
            case IRON: return Items.IRON_INGOT;
            case GOLD: return Items.GOLD_INGOT;
            case STEEL: return MexItems.STEEL_INGOT.get();
            case DIAMOND: return Items.DIAMOND;
            case NETHERITE: return Items.NETHERITE_INGOT;
            case AETHER: return MexItems.STEEL_INGOT.get();
            default: return Items.AIR;
        }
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
        if (RUNE.equals(machine)) {
            return RUNE_RECIPES;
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
