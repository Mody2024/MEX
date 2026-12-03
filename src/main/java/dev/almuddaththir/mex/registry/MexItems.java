package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.item.MexMeleeWeaponItem;
import dev.almuddaththir.mex.item.MexSpearItem;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Central item registration.
 *
 * <p>Weapons are registered from a family x material matrix so adding a new metal
 * automatically yields a full weapon line. Spears keep the dedicated thrust item
 * for backwards compatibility with the first milestone.</p>
 */
public final class MexItems {
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, Mex.MOD_ID);

    /** Materials that get a full weapon line in the item registry. */
    public static final MexMaterial[] CRAFTABLE_MATERIALS = {
        MexMaterial.WOOD, MexMaterial.FLINT, MexMaterial.STONE, MexMaterial.COPPER,
        MexMaterial.BRONZE, MexMaterial.IRON, MexMaterial.GOLD, MexMaterial.STEEL,
        MexMaterial.DIAMOND, MexMaterial.NETHERITE
    };

    private static final Map<WeaponFamily, Map<MexMaterial, RegistryObject<Item>>> WEAPONS =
        new EnumMap<>(WeaponFamily.class);

    // ---- Materials -------------------------------------------------------
    public static final RegistryObject<Item> COPPER_INGOT = material("copper_ingot");
    public static final RegistryObject<Item> BRONZE_INGOT = material("bronze_ingot");
    public static final RegistryObject<Item> STEEL_INGOT = material("steel_ingot");
    public static final RegistryObject<Item> COPPER_NUGGET = material("copper_nugget");
    public static final RegistryObject<Item> BRONZE_NUGGET = material("bronze_nugget");
    public static final RegistryObject<Item> STEEL_NUGGET = material("steel_nugget");
    public static final RegistryObject<Item> FLINT_SHARD = material("flint_shard");
    public static final RegistryObject<Item> COKE = material("coke");
    public static final RegistryObject<Item> STEEL_BLEND = material("steel_blend");
    public static final RegistryObject<Item> BRONZE_BLEND = material("bronze_blend");
    public static final RegistryObject<Item> SLAG = material("slag");
    public static final RegistryObject<Item> RAW_COPPER = material("raw_copper");
    public static final RegistryObject<Item> TIN_INGOT = material("tin_ingot");
    public static final RegistryObject<Item> TIN_NUGGET = material("tin_nugget");
    public static final RegistryObject<Item> TIN_RAW = material("raw_tin");

    // ---- Weapon parts ----------------------------------------------------
    public static final RegistryObject<Item> WEAPON_HEAD = part("weapon_head");
    public static final RegistryObject<Item> WEAPON_SHAFT = part("weapon_shaft");
    public static final RegistryObject<Item> WEAPON_GRIP = part("weapon_grip");
    public static final RegistryObject<Item> WEAPON_BINDING = part("weapon_binding");
    public static final RegistryObject<Item> WEAPON_WEIGHT = part("weapon_weight");
    public static final RegistryObject<Item> WEAPON_ATTACHMENT = part("weapon_attachment");

    // ---- Machines and utility -------------------------------------------
    public static final RegistryObject<Item> TRAVERSE_RIG = ITEMS.register("traverse_rig",
        () -> new dev.almuddaththir.mex.item.TraverseRigItem(
            new Item.Properties().group(ItemGroup.TOOLS).maxStackSize(1).maxDamage(640)));
    public static final RegistryObject<Item> RIG_RANGE_UPGRADE = ITEMS.register("rig_range_upgrade",
        () -> new Item(new Item.Properties().group(ItemGroup.MATERIALS).maxStackSize(16)));
    public static final RegistryObject<Item> RIG_CABLE_UPGRADE = ITEMS.register("rig_cable_upgrade",
        () -> new Item(new Item.Properties().group(ItemGroup.MATERIALS).maxStackSize(16)));
    public static final RegistryObject<Item> VAULT_CORE = material("vault_core");
    public static final RegistryObject<Item> VAULT_LINKER = ITEMS.register("vault_linker",
        () -> new dev.almuddaththir.mex.item.VaultLinkerItem(
            new Item.Properties().group(ItemGroup.TOOLS).maxStackSize(1)));
    public static final RegistryObject<Item> VAULTLING_SPAWN_EGG = ITEMS.register("vaultling_spawn_egg",
        () -> new net.minecraftforge.common.ForgeSpawnEggItem(() -> MexEntities.VAULTLING.get(),
            0x8c8f96, 0x35d6a4, new Item.Properties().group(ItemGroup.MISC)));
    public static final RegistryObject<Item> BOSS_SEAL = ITEMS.register("boss_seal",
        () -> new Item(new Item.Properties().group(ItemGroup.MATERIALS).maxStackSize(16)));
    public static final RegistryObject<Item> CODEX = ITEMS.register("codex",
        () -> new dev.almuddaththir.mex.codex.CodexItem(
            new Item.Properties().group(ItemGroup.MISC).maxStackSize(1)));

    /** Spawn eggs for every MEX creature, registered from the archetype table. */
    private static final java.util.List<RegistryObject<Item>> SPAWN_EGGS = new java.util.ArrayList<>();

    static {
        for (dev.almuddaththir.mex.entity.MobArchetype archetype
                : dev.almuddaththir.mex.entity.MobArchetypes.all()) {
            SPAWN_EGGS.add(ITEMS.register(archetype.id + "_spawn_egg",
                () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    () -> dev.almuddaththir.mex.registry.MexCreatures.type(archetype.id),
                    archetype.primaryColor, archetype.accentColor,
                    new Item.Properties().group(ItemGroup.MISC))));
        }
        // Spears use the dedicated thrusting implementation from milestone 1.
        for (MexMaterial material : CRAFTABLE_MATERIALS) {
            WeaponStats stats = WeaponStats.compute(WeaponFamily.SPEAR, material, 1.0F);
            registerWeapon(WeaponFamily.SPEAR, material, () -> new MexSpearItem(
                MexMeleeWeaponItem.tierFor(material), WeaponFamily.SPEAR, stats));
        }
        for (WeaponFamily family : WeaponFamily.values()) {
            if (family == WeaponFamily.SPEAR) {
                continue;
            }
            for (MexMaterial material : CRAFTABLE_MATERIALS) {
                WeaponStats stats = WeaponStats.compute(family, material, 1.0F);
                registerWeapon(family, material, () -> new MexMeleeWeaponItem(
                    family, MexMeleeWeaponItem.tierFor(material), stats));
            }
        }
    }

    /** Legendary weapons: fixed identities with lore and always-on abilities. */
    public static final java.util.Map<String, RegistryObject<Item>> LEGENDARIES =
        new java.util.LinkedHashMap<>();

    static {
        for (dev.almuddaththir.mex.weapon.LegendaryWeapon legendary
                : dev.almuddaththir.mex.weapon.LegendaryWeapon.ALL) {
            WeaponStats stats = WeaponStats.compute(legendary.family, legendary.material, 1.0F);
            LEGENDARIES.put(legendary.id, ITEMS.register(legendary.getItemName(),
                () -> new dev.almuddaththir.mex.item.LegendaryWeaponItem(legendary, stats)));
        }
    }

    private static void registerWeapon(WeaponFamily family, MexMaterial material,
                                       java.util.function.Supplier<Item> supplier) {
        String name = material.getId() + "_" + family.getId();
        RegistryObject<Item> object = ITEMS.register(name, supplier);
        WEAPONS.computeIfAbsent(family, f -> new EnumMap<>(MexMaterial.class))
            .put(material, object);
    }

    public static java.util.List<RegistryObject<Item>> spawnEggs() {
        return SPAWN_EGGS;
    }

    public static RegistryObject<Item> weapon(WeaponFamily family, MexMaterial material) {
        Map<MexMaterial, RegistryObject<Item>> line = WEAPONS.get(family);
        return line == null ? null : line.get(material);
    }

    public static List<Item> allWeapons() {
        List<Item> out = new ArrayList<>();
        for (Map<MexMaterial, RegistryObject<Item>> line : WEAPONS.values()) {
            for (RegistryObject<Item> object : line.values()) {
                if (object.isPresent()) {
                    out.add(object.get());
                }
            }
        }
        return out;
    }

    /** Machine upgrade modules (see {@code MachineUpgrade}). */
    public static final java.util.Map<String, RegistryObject<Item>> MACHINE_UPGRADES =
        new java.util.LinkedHashMap<>();

    static {
        for (dev.almuddaththir.mex.machine.MachineUpgrade upgrade
                : dev.almuddaththir.mex.machine.MachineUpgrade.values()) {
            MACHINE_UPGRADES.put(upgrade.getId(), ITEMS.register(upgrade.getId(),
                () -> new dev.almuddaththir.mex.item.MachineUpgradeItem(upgrade)));
        }
    }

    private static RegistryObject<Item> material(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().group(ItemGroup.MATERIALS)));
    }

    private static RegistryObject<Item> part(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().group(ItemGroup.MATERIALS)));
    }

    /** Legacy alias kept so older resource references keep working. */
    public static RegistryObject<Item> spear(MexMaterial material) {
        return weapon(WeaponFamily.SPEAR, material);
    }

    private MexItems() {
    }
}
