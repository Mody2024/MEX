package dev.almuddaththir.mex.logic;

import dev.almuddaththir.mex.machine.MachineHeat;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Standalone runtime checks for the pure gameplay maths (no Minecraft classes).
 *
 * <p>These run in CI with a plain JDK against the real production sources, so the weapon
 * stat curve and the heat model are verified by execution rather than by inspection. They
 * are not a game test: nothing here touches entities, worlds or rendering.</p>
 */
public final class LogicChecks {
    private static final List<String> FAILURES = new ArrayList<>();

    public static void main(String[] args) {
        checkMaterialProgressionIsMonotonic();
        checkWeaponStatsAreSane();
        checkReachAndCooldownCurves();
        checkHeatBands();
        checkHeatQualityAndScrap();
        report();
    }

    // ---- materials -------------------------------------------------------

    /**
     * Materials are listed in progression order. Gold is a deliberate exception: it trades
     * raw damage for speed and enchantability, so the rule is "damage never drops unless the
     * material also gets faster".
     */
    private static void checkMaterialProgressionIsMonotonic() {
        int before = FAILURES.size();
        MexMaterial previous = null;
        for (MexMaterial material : MexMaterial.values()) {
            if (material.baseDurability() <= 0) {
                FAILURES.add("material " + material.getId() + " has no durability");
            }
            if (material.getDamageFactor() <= 0 || material.getSpeedFactor() <= 0) {
                FAILURES.add("material " + material.getId() + " has a non-positive factor");
            }
            if (previous != null) {
                boolean damageDropped = material.getDamageFactor() < previous.getDamageFactor();
                boolean compensated = material.getSpeedFactor() > previous.getSpeedFactor()
                    || material.getEnchantabilityFactor() > previous.getEnchantabilityFactor();
                if (damageDropped && !compensated) {
                    FAILURES.add("material damage regressed at " + material.getId() + " ("
                        + material.getDamageFactor() + " < " + previous.getDamageFactor()
                        + ") with no speed/enchantability trade-off");
                }
            }
            previous = material;
        }
        String[] ids = new String[MexMaterial.values().length];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = MexMaterial.values()[i].getId();
            if (MexMaterial.byId(ids[i]) != MexMaterial.values()[i]) {
                FAILURES.add("material id round-trip failed for " + ids[i]);
            }
        }
        note("checked " + ids.length + " materials for progression order, trade-offs and ids",
            before);
    }

    // ---- weapon stats ----------------------------------------------------

    private static void checkWeaponStatsAreSane() {
        int before = FAILURES.size();
        for (WeaponFamily family : WeaponFamily.values()) {
            for (MexMaterial material : MexMaterial.values()) {
                WeaponStats stats = WeaponStats.compute(family, material, 1.0F);
                String where = family.getId() + "/" + material.getId();
                if (stats.attackDamage <= 0) {
                    FAILURES.add(where + " has non-positive damage");
                }
                // attackSpeed is the vanilla attribute modifier; final speed is 4 + modifier.
                // Spears and other long families are intentionally faster than vanilla swords,
                // but nothing should reach vanilla-axe territory (final speed around 1).
                double finalSpeed = 4.0D + stats.attackSpeed;
                if (finalSpeed < 1.0D || finalSpeed > 9.0D) {
                    FAILURES.add(where + " has implausible final attack speed " + finalSpeed);
                }
                if (stats.reach < 1.5D || stats.reach > 8.0D) {
                    FAILURES.add(where + " has implausible reach " + stats.reach);
                }
                if (stats.maxDurability < 12 || stats.maxDurability > 12000) {
                    FAILURES.add(where + " has implausible durability " + stats.maxDurability);
                }
                if (stats.armorPenetration < 0.0D || stats.armorPenetration > 0.95D) {
                    FAILURES.add(where + " has out-of-range armour penetration "
                        + stats.armorPenetration);
                }
                if (stats.critChance < 0.0D || stats.critChance > 0.6D) {
                    FAILURES.add(where + " has out-of-range crit chance " + stats.critChance);
                }
                if (stats.cooldownTicks < 3 || stats.cooldownTicks > 45) {
                    FAILURES.add(where + " has implausible cooldown " + stats.cooldownTicks);
                }
                if (stats.exhaustion > 1.5D) {
                    FAILURES.add(where + " drains implausible stamina " + stats.exhaustion);
                }
                if (stats.exhaustion <= 0.0D) {
                    FAILURES.add(where + " costs no exhaustion");
                }
            }
        }
        note("validated " + WeaponFamily.values().length * MexMaterial.values().length
            + " family/material stat blocks", before);
    }

    /**
     * Family ordering must hold for every material, not just the cheapest: a halberd is a
     * heavier weapon than a dagger and must never swing faster or cost less stamina.
     */
    private static void checkReachAndCooldownCurves() {
        int before = FAILURES.size();
        Map<MexMaterial, WeaponStats> daggers = new EnumMap<>(MexMaterial.class);
        Map<MexMaterial, WeaponStats> halberds = new EnumMap<>(MexMaterial.class);
        for (MexMaterial material : MexMaterial.values()) {
            daggers.put(material, WeaponStats.compute(WeaponFamily.DAGGER, material, 1.0F));
            halberds.put(material, WeaponStats.compute(WeaponFamily.HALBERD, material, 1.0F));
        }
        for (MexMaterial material : MexMaterial.values()) {
            WeaponStats dagger = daggers.get(material);
            WeaponStats halberd = halberds.get(material);
            if (halberd.reach <= dagger.reach) {
                FAILURES.add("halberd does not outreach dagger for " + material.getId());
            }
            if (halberd.attackDamage <= dagger.attackDamage) {
                FAILURES.add("halberd does not outdamage dagger for " + material.getId());
            }
            if (halberd.cooldownTicks < dagger.cooldownTicks) {
                FAILURES.add("halberd swings faster than dagger for " + material.getId());
            }
            if (halberd.exhaustion <= dagger.exhaustion) {
                FAILURES.add("halberd costs less stamina than dagger for " + material.getId());
            }
        }
        note("verified reach/damage/cooldown ordering between dagger and halberd", before);
    }

    // ---- heat model ------------------------------------------------------

    private static void checkHeatBands() {
        int before = FAILURES.size();
        MachineHeat heat = new MachineHeat();
        // Machines clamp max heat to a sane floor (200); use that as the test scale.
        heat.setMaxHeat(1000);
        if (heat.getMaxHeat() != 1000) {
            FAILURES.add("max heat was not accepted: " + heat.getMaxHeat());
        }
        int[][] expected = {
            {0, MachineHeat.COLD}, {249, MachineHeat.COLD}, {250, MachineHeat.WARMING},
            {449, MachineHeat.WARMING}, {450, MachineHeat.OPTIMAL}, {780, MachineHeat.OPTIMAL},
            {781, MachineHeat.HOT}, {920, MachineHeat.HOT}, {921, MachineHeat.OVERHEATED},
            {1000, MachineHeat.OVERHEATED},
        };
        for (int[] pair : expected) {
            heat.addHeat(pair[0] - heat.getHeat());
            int band = heat.band();
            if (band != pair[1]) {
                FAILURES.add("heat " + pair[0] + " mapped to band " + band + " not " + pair[1]);
            }
        }
        heat.addHeat(500);
        if (heat.getHeat() != 1000) {
            FAILURES.add("heat exceeded its maximum: " + heat.getHeat());
        }
        heat.cool(1000);
        if (heat.getHeat() != 0) {
            FAILURES.add("heat went below zero: " + heat.getHeat());
        }
        note("checked all five heat bands and the clamps", before);
    }

    private static void checkHeatQualityAndScrap() {
        int before = FAILURES.size();
        MachineHeat heat = new MachineHeat();
        heat.setMaxHeat(1000);
        heat.addHeat(500);  // optimal
        if (heat.qualityDelta(0) <= 0) {
            FAILURES.add("optimal heat should improve quality");
        }
        if (heat.scrapChance() != 0.0F) {
            FAILURES.add("optimal heat should never scrap");
        }
        if (Math.abs(heat.progressMultiplier() - 1.0F) > 0.001F) {
            FAILURES.add("optimal heat should have a neutral progress multiplier");
        }
        heat.addHeat(1000); // overheated
        if (heat.qualityDelta(0) >= 0) {
            FAILURES.add("overheated heat should reduce quality");
        }
        if (heat.scrapChance() <= 0.0F) {
            FAILURES.add("overheated heat should carry a scrap risk");
        }
        heat.cool(1000);    // cold
        if (heat.progressMultiplier() != 0.0F) {
            FAILURES.add("cold machines must not make progress");
        }
        for (int band = 0; band <= 4; band++) {
            String key = bandKey(heat, band);
            if (key == null || !key.startsWith("machine.mex.heat.")) {
                FAILURES.add("missing translation key for heat band " + band);
            }
        }
        note("checked heat quality deltas, scrap risk and band translation keys", before);
    }

    private static String bandKey(MachineHeat heat, int band) {
        // One representative heat value per band on the 0..1000 test scale.
        int[] targets = {100, 300, 500, 850, 960};
        int target = targets[Math.max(0, Math.min(targets.length - 1, band))];
        heat.addHeat(target - heat.getHeat());
        String key = heat.bandTranslationKey();
        return heat.band() == band ? key : null;
    }

    // ---- reporting -------------------------------------------------------

    private static void note(String message, int failuresBefore) {
        boolean clean = FAILURES.size() == failuresBefore;
        System.out.println((clean ? "[pass] " : "[fail] ") + message);
    }

    private static void report() {
        if (FAILURES.isEmpty()) {
            System.out.println("logic checks passed");
            return;
        }
        for (String failure : FAILURES) {
            System.out.println("[fail] " + failure);
        }
        System.out.println("logic checks FAILED: " + FAILURES.size());
        System.exit(1);
    }

    private LogicChecks() {
    }
}
