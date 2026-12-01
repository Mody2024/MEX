package dev.almuddaththir.mex;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import org.junit.Test;

/** Stats are computed, never hardcoded, so the whole matrix is checked here. */
public class WeaponStatsTest {
    @Test
    public void theWholeMatrixProducesSaneStats() {
        for (WeaponFamily family : WeaponFamily.values()) {
            for (MexMaterial material : MexMaterial.values()) {
                WeaponStats stats = WeaponStats.compute(family, material, 1.0F);
                String id = material.getId() + "_" + family.getId();
                assertTrue(id + " damage", stats.attackDamage > 0.0D);
                assertTrue(id + " speed", stats.attackSpeed > 0.0D);
                // Wooden hafts are modelled 0.05 shorter than the family norm, and the
                // stats are rounded to two decimals, so allow a rounding epsilon.
                assertTrue(id + " reach",
                    stats.reach >= family.getReach() - 0.05D - 1.0E-4D);
                assertTrue(id + " durability", stats.maxDurability >= 12);
                assertTrue(id + " cooldown", stats.cooldownTicks >= 3);
                assertTrue(id + " armour pen", stats.armorPenetration >= 0.0D);
                assertTrue(id + " armour pen cap", stats.armorPenetration <= 0.95D);
                assertTrue(id + " crit", stats.critChance >= 0.0D && stats.critChance <= 0.6D);
                assertTrue(id + " weight", stats.weight > 0.0D);
            }
        }
    }

    @Test
    public void betterMaterialsDealMoreDamage() {
        double wood = WeaponStats.compute(WeaponFamily.SPEAR, MexMaterial.WOOD, 1.0F).attackDamage;
        double iron = WeaponStats.compute(WeaponFamily.SPEAR, MexMaterial.IRON, 1.0F).attackDamage;
        double netherite = WeaponStats.compute(WeaponFamily.SPEAR, MexMaterial.NETHERITE, 1.0F).attackDamage;
        assertTrue(wood < iron);
        assertTrue(iron < netherite);
    }

    @Test
    public void armourPiercingFamiliesPierceMoreArmour() {
        // The war pick exists to break plate; the dagger does not.
        double warPick = WeaponStats.compute(WeaponFamily.WAR_PICK, MexMaterial.IRON, 1.0F).armorPenetration;
        double dagger = WeaponStats.compute(WeaponFamily.DAGGER, MexMaterial.IRON, 1.0F).armorPenetration;
        double greatsword = WeaponStats.compute(WeaponFamily.GREATSWORD, MexMaterial.IRON, 1.0F).armorPenetration;
        assertTrue(warPick > dagger);
        assertTrue(greatsword > dagger);
    }

    @Test
    public void staggerStaysInsideAPlayableBand() {
        for (WeaponFamily family : WeaponFamily.values()) {
            for (MexMaterial material : MexMaterial.values()) {
                double stagger = WeaponStats.compute(family, material, 1.0F).stagger;
                assertTrue(material.getId() + "_" + family.getId() + " stagger low", stagger > 0.0D);
                assertTrue(material.getId() + "_" + family.getId() + " stagger high", stagger < 0.75D);
            }
        }
    }

    @Test
    public void polearmsOutReachDaggers() {
        double spear = WeaponStats.compute(WeaponFamily.SPEAR, MexMaterial.IRON, 1.0F).reach;
        double dagger = WeaponStats.compute(WeaponFamily.DAGGER, MexMaterial.IRON, 1.0F).reach;
        assertTrue(spear > dagger);
    }

    @Test
    public void partQualityScalesDamageAndDurability() {
        WeaponStats plain = WeaponStats.compute(WeaponFamily.GREATSWORD, MexMaterial.STEEL, 1.0F);
        WeaponStats masterwork = WeaponStats.compute(WeaponFamily.GREATSWORD, MexMaterial.STEEL, 1.5F);
        assertTrue(masterwork.attackDamage > plain.attackDamage);
        assertTrue(masterwork.maxDurability >= plain.maxDurability);
    }

    @Test
    public void attackSpeedModifierMatchesVanillaConvention() {
        for (WeaponFamily family : WeaponFamily.values()) {
            WeaponStats stats = WeaponStats.compute(family, MexMaterial.IRON, 1.0F);
            assertEquals(stats.attackSpeed - 4.0D, stats.attackSpeedModifier(), 0.0001D);
        }
    }

    @Test
    public void aFasterMaterialShortensTheCooldownOfTheSameWeapon() {
        // Cooldown scales with (1.35 - 0.45 * attackSpeed), so within one family a
        // quicker material always recovers at least as fast as a slower one.
        for (WeaponFamily family : WeaponFamily.values()) {
            WeaponStats slow = WeaponStats.compute(family, MexMaterial.WOOD, 1.0F);
            WeaponStats quick = WeaponStats.compute(family, MexMaterial.GOLD, 1.0F);
            assertTrue(family.getId() + " gold should be quicker than wood",
                quick.attackSpeed >= slow.attackSpeed);
            assertTrue(family.getId() + " cooldown should follow speed",
                quick.cooldownTicks <= slow.cooldownTicks);
        }
    }

    @Test
    public void armourPenetrationIsNotSaturated() {
        // Regression guard: the old additive formula pinned nearly every weapon at the
        // 0.95 cap, so piercing was indistinguishable between a wood dagger and netherite.
        double woodDagger = WeaponStats.compute(WeaponFamily.DAGGER, MexMaterial.WOOD, 1.0F).armorPenetration;
        double netheritePick = WeaponStats.compute(WeaponFamily.WAR_PICK, MexMaterial.NETHERITE, 1.0F).armorPenetration;
        assertTrue("wood dagger should barely pierce, was " + woodDagger, woodDagger < 0.25D);
        assertTrue("netherite war pick should pierce hard, was " + netheritePick, netheritePick > 0.45D);
        assertTrue(netheritePick > woodDagger + 0.2D);
    }
}
