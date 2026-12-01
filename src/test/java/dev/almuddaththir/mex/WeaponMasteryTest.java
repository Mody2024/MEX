package dev.almuddaththir.mex;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import dev.almuddaththir.mex.weapon.WeaponMastery;
import org.junit.Test;

/** The mastery curve and its bonuses must be monotonic and bounded. */
public class WeaponMasteryTest {
    @Test
    public void noExperienceMeansNoRank() {
        assertEquals(0, WeaponMastery.levelForExperience(0));
        assertEquals(0, WeaponMastery.levelForExperience(WeaponMastery.experienceForLevel(1) - 1));
        assertEquals(1, WeaponMastery.levelForExperience(WeaponMastery.experienceForLevel(1)));
    }

    @Test
    public void theCurveIsMonotonicAndCapped() {
        int previous = 0;
        for (int level = 1; level <= WeaponMastery.MAX_LEVEL; level++) {
            int xp = WeaponMastery.experienceForLevel(level);
            assertTrue("curve must rise", xp > previous);
            assertEquals(level, WeaponMastery.levelForExperience(xp));
            previous = xp;
        }
        assertEquals(WeaponMastery.MAX_LEVEL,
            WeaponMastery.levelForExperience(Integer.MAX_VALUE / 2));
    }

    @Test
    public void bonusesGrowWithRankAndStayBounded() {
        float damage0 = WeaponMastery.damageMultiplier(0);
        float damage10 = WeaponMastery.damageMultiplier(WeaponMastery.MAX_LEVEL);
        assertTrue(damage10 > damage0);
        assertEquals(1.0F, damage0, 0.0001F);
        assertEquals(1.30F, damage10, 0.0001F);

        assertTrue(WeaponMastery.cooldownMultiplier(WeaponMastery.MAX_LEVEL)
            < WeaponMastery.cooldownMultiplier(0));
        assertTrue(WeaponMastery.cooldownMultiplier(99) >= 0.75F);
        assertTrue(WeaponMastery.exhaustionMultiplier(WeaponMastery.MAX_LEVEL)
            < WeaponMastery.exhaustionMultiplier(0));
        assertTrue(WeaponMastery.exhaustionMultiplier(99) >= 0.70F);
    }

    @Test
    public void negativeRanksNeverBoostAnything() {
        assertEquals(1.0F, WeaponMastery.damageMultiplier(-5), 0.0001F);
        assertEquals(1.0F, WeaponMastery.cooldownMultiplier(-5), 0.0001F);
    }
}
