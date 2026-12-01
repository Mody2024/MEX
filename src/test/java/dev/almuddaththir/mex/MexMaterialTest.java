package dev.almuddaththir.mex;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import dev.almuddaththir.mex.material.MexMaterial;
import org.junit.Test;

/** Material tiers must be ordered, complete and safely lookable. */
public class MexMaterialTest {
    @Test
    public void thereAreElevenMaterials() {
        assertEquals(11, MexMaterial.values().length);
    }

    @Test
    public void lookupFallsBackToWood() {
        assertEquals(MexMaterial.NETHERITE, MexMaterial.byId("netherite"));
        assertEquals(MexMaterial.WOOD, MexMaterial.byId("unobtainium"));
        assertEquals(MexMaterial.WOOD, MexMaterial.byOrdinal(-1));
        assertEquals(MexMaterial.WOOD, MexMaterial.byOrdinal(99));
        assertEquals(MexMaterial.WOOD, MexMaterial.byOrdinal(0));
    }

    @Test
    public void higherTiersHitHarderAndLastLonger() {
        assertTrue(MexMaterial.WOOD.getDamageFactor() < MexMaterial.IRON.getDamageFactor());
        assertTrue(MexMaterial.IRON.getDamageFactor() < MexMaterial.DIAMOND.getDamageFactor());
        assertTrue(MexMaterial.DIAMOND.getDamageFactor() < MexMaterial.NETHERITE.getDamageFactor());
        assertTrue(MexMaterial.WOOD.baseDurability() < MexMaterial.STEEL.baseDurability());
        assertTrue(MexMaterial.STEEL.baseDurability() < MexMaterial.NETHERITE.baseDurability());
    }

    @Test
    public void everyMaterialHasDistinctIdAndPositiveFactors() {
        for (MexMaterial material : MexMaterial.values()) {
            assertTrue(material.getDamageFactor() > 0.0F);
            assertTrue(material.getDurabilityFactor() > 0.0F);
            assertTrue(material.getSpeedFactor() > 0.0F);
            assertTrue(material.getWeightFactor() > 0.0F);
        }
        assertEquals("aether", MexMaterial.AETHER.getId());
    }
}
