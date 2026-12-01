package dev.almuddaththir.mex;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import dev.almuddaththir.mex.weapon.WeaponFamily;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/** The weapon matrix must stay complete and internally consistent. */
public class WeaponFamilyTest {
    @Test
    public void thereAreThirteenFamilies() {
        assertEquals(13, WeaponFamily.values().length);
    }

    @Test
    public void everyFamilyHasAUniqueId() {
        Set<String> ids = new HashSet<>();
        for (WeaponFamily family : WeaponFamily.values()) {
            assertTrue("duplicate family id " + family.getId(), ids.add(family.getId()));
            assertTrue(family.getId() + " must not contain spaces", !family.getId().contains(" "));
        }
    }

    @Test
    public void everyFamilyHasUsableCombatNumbers() {
        for (WeaponFamily family : WeaponFamily.values()) {
            assertTrue(family.getId() + " damage", family.getBaseDamage() > 0);
            assertTrue(family.getId() + " reach", family.getReach() > 1.0D);
            assertTrue(family.getId() + " weight", family.getWeightBase() > 0.0F);
            assertTrue(family.getId() + " cooldown", family.getCooldownTicks() > 0);
            assertTrue(family.getId() + " exhaustion", family.getExhaustionCost() > 0.0F);
        }
    }

    @Test
    public void behaviourGroupsMatchTheirMembers() {
        assertTrue(WeaponFamily.SPEAR.isPolearm());
        assertTrue(WeaponFamily.GLAIVE.isPolearm());
        assertTrue(WeaponFamily.HALBERD.isPolearm());
        assertFalse(WeaponFamily.DAGGER.isPolearm());
        assertTrue(WeaponFamily.BOOMERANG.isThrown());
        assertTrue(WeaponFamily.JAVELIN.isThrown());
        assertTrue(WeaponFamily.THROWING_KNIFE.isThrown());
        assertTrue(WeaponFamily.GREATSWORD.isTwoHanded());
        assertTrue(WeaponFamily.BATTLEAXE.isTwoHanded());
        assertFalse(WeaponFamily.DAGGER.isTwoHanded());
        assertFalse(WeaponFamily.RAPIER.isTwoHanded());
    }

    @Test
    public void lookupFallsBackToTheSpear() {
        assertEquals(WeaponFamily.SPEAR, WeaponFamily.byId("SPEAR"));
        assertEquals(WeaponFamily.HALBERD, WeaponFamily.byId("halberd"));
        assertEquals(WeaponFamily.SPEAR, WeaponFamily.byId("does_not_exist"));
        assertEquals(WeaponFamily.SPEAR, WeaponFamily.byId(null));
    }

    @Test
    public void translationKeysAreNamespaced() {
        for (WeaponFamily family : WeaponFamily.values()) {
            assertEquals("weapon.mex." + family.getId(), family.getTranslationKey());
        }
    }
}
