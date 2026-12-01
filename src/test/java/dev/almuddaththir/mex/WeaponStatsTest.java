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
                // Wooden hafts are modelled 0.05 shorter than the family norm.
                assertTrue(id + " reach", stats.reach >= family.getReach() - 0.05D);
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
    public void heavyFamiliesStaggerMoreThanLightOnes() {
        double dagger = WeaponStats.compute(WeaponFamily.DAGGER, MexMaterial.IRON, 1.0F).stagger;
        double mace = WeaponStats.compute(WeaponFamily.MACE, MexMaterial.IRON, 1.0F).stagger;
        assertTrue(dagger < mace);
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
    public void fasterFamiliesGetShorterCooldowns() {
        WeaponStats dagger = WeaponStats.compute(WeaponFamily.DAGGER, MexMaterial.IRON, 1.0F);
        WeaponStats greatsword = WeaponStats.compute(WeaponFamily.GREATSWORD, MexMaterial.IRON, 1.0F);
        assertTrue(dagger.cooldownTicks <= greatsword.cooldownTicks);
    }
}
