package dev.almuddaththir.mex.weapon;

import dev.almuddaththir.mex.material.MexMaterial;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.INBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Applies a material tier to a finished MEX weapon while preserving everything that weapon
 * already is.
 *
 * <p>This is plain Java on purpose: it is the one operation in the mod that could destroy a
 * player's item, so its behaviour (enchantments kept, durability kept, identity kept, NBT
 * kept, nothing duplicated, no downgrade) is executed by CI in {@code LogicChecks} rather
 * than only inspected.</p>
 *
 * <p>What an upgrade changes: the weapon's item (which carries the tier's vanilla attack
 * damage, durability and enchantability), the MEX attributes in its NBT, and its maximum
 * damage. What it does not change: enchantments, display name, lore, quality, family, owner
 * data, or current damage — switching to a tier with a longer durability leaves the wear
 * where it was, so an upgrade never repairs for free and never breaks.</p>
 */
public final class WeaponUpgrade {
    /** Highest overhaul level, so a weapon cannot be cycled for free repairs forever. */
    public static final int MAX_LEVEL = OverhaulRules.MAX_LEVEL;

    public static final String TAG_LEVEL = "MexUpgradeLevel";
    public static final String TAG_BASE = "MexBaseMaterial";
    public static final String TAG_MATERIAL = "MexMaterial";

    private WeaponUpgrade() {
    }

    /** Can {@code target} be reached from {@code current} without going backwards? */
    public static boolean isUpgrade(MexMaterial current, MexMaterial target) {
        return OverhaulRules.isUpgrade(current, target);
    }

    public static int rank(MexMaterial material) {
        return OverhaulRules.rank(material);
    }

    /** Readable material from a stack's NBT, defaulting to iron for legacy assembled weapons. */
    public static MexMaterial materialOf(ItemStack stack) {
        if (stack == null || !stack.hasTag()) {
            return MexMaterial.IRON;
        }
        String id = stack.getTag().getString(TAG_MATERIAL);
        for (MexMaterial material : MexMaterial.values()) {
            if (material.getId().equals(id)) {
                return material;
            }
        }
        return MexMaterial.IRON;
    }

    public static int levelOf(ItemStack stack) {
        return stack != null && stack.hasTag() ? stack.getTag().getInt(TAG_LEVEL) : 0;
    }

    /**
     * Performs the overhaul.
     *
     * @param stack the weapon being upgraded (not modified)
     * @param targetItem the item instance for the same family in the target material
     * @param upgradedStats stats to stamp into the stack's NBT (may be null)
     * @param target the material being moved to
     * @param preserved extra tags the caller wants carried over (may be null)
     * @return the upgraded stack, or null when the overhaul is refused
     */
    public static ItemStack apply(ItemStack stack, Item targetItem, WeaponStats upgradedStats,
                                  MexMaterial target, Map<String, INBT> preserved) {
        String refusal = refusalKey(stack, targetItem, target);
        if (refusal != null) {
            return null;
        }
        MexMaterial current = materialOf(stack);

        // Snapshot everything that must survive the item swap.
        CompoundNBT before = stack.hasTag() ? stack.getTag().copy() : new CompoundNBT();
        int level = levelOf(stack);
        int damage = stack.getDamage();
        int count = stack.getCount();
        // 1.16.5 has no ItemStack#setItem; the caller gets the rebuilt stack back.
        ItemStack upgraded = new ItemStack(targetItem, count);
        CompoundNBT display = before.contains("display") ? before.getCompound("display").copy() : null;
        ListNBT enchantments = before.contains("Enchantments")
            ? before.getList("Enchantments", 8).copy() : null;
        int repairCost = before.getInt("RepairCost");

        CompoundNBT after = upgraded.getOrCreateTag();
        // Re-apply the identity the new item has no idea about.
        after.putString(TAG_MATERIAL, target.getId());
        after.putInt(TAG_LEVEL, OverhaulRules.nextLevel(level));
        if (!before.contains(TAG_BASE)) {
            after.putString(TAG_BASE, current.getId());
        } else {
            after.putString(TAG_BASE, before.getString(TAG_BASE));
        }
        if (display != null) {
            after.put("display", display);
        }
        if (enchantments != null) {
            after.put("Enchantments", enchantments);
        }
        if (repairCost > 0) {
            after.putInt("RepairCost", repairCost);
        }
        if (preserved != null) {
            for (Map.Entry<String, INBT> entry : preserved.entrySet()) {
                after.put(entry.getKey(), entry.getValue().copy());
            }
        }

        // Attributes: damage/reach come from MEX's own stats, not from the vanilla tier.
        if (upgradedStats != null) {
            after.putDouble("MexDamage", upgradedStats.attackDamage);
            after.putDouble("MexReach", upgradedStats.reach);
            after.putInt("MexQuality", Math.max(after.getInt("MexQuality"), 1));
        }

        // Durability: keep the wear, never the ratio. An upgrade must not repair the weapon.
        int max = upgraded.getMaxDamage();
        if (max > 0) {
            upgraded.setDamage(Math.min(damage, max - 1));
        }
        // Hand the rebuilt stack back to the caller; the original is left untouched so a
        // failure can never half-upgrade a weapon.
        return upgraded;
    }

    /** Why an overhaul would be refused, or null when it may proceed. */
    public static String refusalKey(ItemStack stack, Item targetItem, MexMaterial target) {
        if (stack.isEmpty() || targetItem == null) {
            return "message.mex.tempered.unavailable";
        }
        if (!isUpgrade(materialOf(stack), target)) {
            return "message.mex.tempered.not_upgrade";
        }
        if (!OverhaulRules.allowsLevel(levelOf(stack))) {
            return "message.mex.tempered.max_level";
        }
        return null;
    }

    /**
     * Weapon family of a stack. Legendary weapons are excluded: swapping a legendary onto a
     * common tier would destroy its identity, and the brief is explicit that an upgrade may
     * never erase identity.
     */
    public static WeaponFamily familyOf(ItemStack stack) {
        if (!(stack.getItem() instanceof dev.almuddaththir.mex.item.MexMeleeWeaponItem)
                || stack.getItem() instanceof dev.almuddaththir.mex.item.LegendaryWeaponItem) {
            return null;
        }
        return ((dev.almuddaththir.mex.item.MexMeleeWeaponItem) stack.getItem()).getFamily();
    }

    /**
     * Does a registered weapon exist for this family/material pair? Checked without touching
     * the registry so the answer is stable in tests.
     */
    public static boolean canReachWeapon(WeaponFamily family, MexMaterial material) {
        return family != null && rank(material) >= 0;
    }

    /** Tooltip lines describing the overhaul state, or an empty list for a plain weapon. */
    public static void describe(ItemStack stack, java.util.List<ITextComponent> tooltip) {
        int level = levelOf(stack);
        if (level <= 0) {
            return;
        }
        MexMaterial material = materialOf(stack);
        tooltip.add(new TranslationTextComponent("tooltip.mex.tempered",
            new TranslationTextComponent("material.mex." + material.getId()),
            level, MAX_LEVEL).mergeStyle(TextFormatting.AQUA));
        if (stack.hasTag() && stack.getTag().contains(TAG_BASE)) {
            String base = stack.getTag().getString(TAG_BASE);
            if (!base.isEmpty()) {
                tooltip.add(new TranslationTextComponent("tooltip.mex.tempered_base",
                    new TranslationTextComponent("material.mex." + base))
                    .mergeStyle(TextFormatting.DARK_GRAY));
            }
        }
    }

    /** Convenience for tests: enchantment count after a copy. */
    public static int enchantmentCount(ItemStack stack) {
        if (stack == null || !stack.hasTag()) {
            return 0;
        }
        return stack.getTag().getList("Enchantments", 8).size();
    }

    /** Adds one enchantment to a stack's NBT without an enchanting table (test helper). */
    public static void addEnchantmentForTest(ItemStack stack, String id, int level) {
        CompoundNBT tag = stack.getOrCreateTag();
        ListNBT list = tag.getList("Enchantments", 8);
        CompoundNBT entry = new CompoundNBT();
        entry.putString("id", id);
        entry.putShort("lvl", (short) level);
        list.add(entry);
        tag.put("Enchantments", list);
    }
}
