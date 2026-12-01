package dev.almuddaththir.mex;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import dev.almuddaththir.mex.machine.MachineHeat;
import org.junit.Test;

/** The heat band model drives every quality roll in the mod, so it must be exact. */
public class MachineHeatTest {
    @Test
    public void aColdMachineIsInTheColdBand() {
        assertEquals(MachineHeat.COLD, new MachineHeat().band());
        assertEquals(0.0F, new MachineHeat().progressMultiplier(), 0.0001F);
    }

    @Test
    public void heatIsClampedToTheMaximum() {
        MachineHeat heat = new MachineHeat();
        heat.addHeat(999999);
        assertEquals(heat.getMaxHeat(), heat.getHeat());
        assertEquals(MachineHeat.OVERHEATED, heat.band());
    }

    @Test
    public void coolingNeverGoesBelowZero() {
        MachineHeat heat = new MachineHeat();
        heat.addHeat(500);
        heat.cool(99999);
        assertEquals(0, heat.getHeat());
    }

    @Test
    public void optimalBandBeatsOverheatedQuality() {
        MachineHeat optimal = new MachineHeat();
        optimal.addHeat((int) (optimal.getMaxHeat() * 0.6D));
        MachineHeat overheated = new MachineHeat();
        overheated.addHeat(overheated.getMaxHeat());
        assertEquals(MachineHeat.OPTIMAL, optimal.band());
        assertEquals(MachineHeat.OVERHEATED, overheated.band());
        assertTrue(optimal.qualityDelta(0) > overheated.qualityDelta(0));
        assertTrue(optimal.scrapChance() == 0.0F);
        assertEquals(0.35F, overheated.scrapChance(), 0.0001F);
    }

    @Test
    public void overheatedMachinesWorkFasterButWorse() {
        MachineHeat heat = new MachineHeat();
        heat.addHeat(heat.getMaxHeat());
        assertEquals(2.0F, heat.progressMultiplier(), 0.0001F);
        assertTrue(heat.qualityDelta(0) < 0);
    }

    @Test
    public void maxHeatHasAFloor() {
        MachineHeat heat = new MachineHeat();
        heat.setMaxHeat(10);
        assertEquals(200, heat.getMaxHeat());
    }

    @Test
    public void everyBandHasATranslationKey() {
        MachineHeat heat = new MachineHeat();
        int[] ratios = {0, 30, 60, 85, 100};
        for (int ratio : ratios) {
            heat.addHeat(-heat.getHeat());
            heat.addHeat((int) (heat.getMaxHeat() * ratio / 100.0D));
            assertTrue(heat.bandTranslationKey().startsWith("machine.mex.heat."));
        }
    }
}
