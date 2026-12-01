package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.item.MexItemTier;
import dev.almuddaththir.mex.item.MexSpearItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

public final class MexItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Mex.MOD_ID);
    public static final RegistryObject<Item> COPPER_INGOT = material("copper_ingot");
    public static final RegistryObject<Item> BRONZE_INGOT = material("bronze_ingot");
    public static final RegistryObject<Item> STEEL_INGOT = material("steel_ingot");

    public static final RegistryObject<Item> WOOD_SPEAR = spear("wood_spear", MexItemTier.WOOD, 2, -2.8F);
    public static final RegistryObject<Item> FLINT_SPEAR = spear("flint_spear", MexItemTier.FLINT, 2, -2.8F);
    public static final RegistryObject<Item> STONE_SPEAR = spear("stone_spear", MexItemTier.STONE, 3, -2.9F);
    public static final RegistryObject<Item> COPPER_SPEAR = spear("copper_spear", MexItemTier.COPPER, 3, -2.7F);
    public static final RegistryObject<Item> BRONZE_SPEAR = spear("bronze_spear", MexItemTier.BRONZE, 3, -2.6F);
    public static final RegistryObject<Item> IRON_SPEAR = spear("iron_spear", MexItemTier.IRON, 4, -2.8F);
    public static final RegistryObject<Item> GOLD_SPEAR = spear("gold_spear", MexItemTier.GOLD, 3, -2.4F);
    public static final RegistryObject<Item> STEEL_SPEAR = spear("steel_spear", MexItemTier.STEEL, 4, -2.6F);
    public static final RegistryObject<Item> DIAMOND_SPEAR = spear("diamond_spear", MexItemTier.DIAMOND, 5, -2.7F);
    public static final RegistryObject<Item> NETHERITE_SPEAR = spear("netherite_spear", MexItemTier.NETHERITE, 6, -2.6F);

    private static RegistryObject<Item> material(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().group(ItemGroup.MATERIALS)));
    }
    private static RegistryObject<Item> spear(String name, MexItemTier tier, int damage, float speed) {
        return ITEMS.register(name, () -> new MexSpearItem(tier, damage, speed));
    }
    private MexItems() {}
}
