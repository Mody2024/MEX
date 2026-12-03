package dev.almuddaththir.mex.logic;

import dev.almuddaththir.mex.machine.MachineHeat;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.CombatMath;
import dev.almuddaththir.mex.entity.BossArchetypes;
import dev.almuddaththir.mex.entity.VaultMath;
import dev.almuddaththir.mex.entity.BossTelegraph;
import dev.almuddaththir.mex.weapon.OverhaulRules;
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
        checkVaultCapacity();
        checkBossTelegraphs();
        checkWeaponUpgradeRules();
        checkEnchantmentDamage();
        checkMomentumAndSituationalBonuses();
        checkElytraDive();
        checkSprintAndReachCaps();
        checkCooldowns();
        checkHeatBands();
        checkHeatQualityAndScrap();
        report();
    }

    // ---- Vaultling storage -----------------------------------------------

    /** Capacity growth and the "never lose slots on load" guarantee, via VaultMath. */
    private static void checkVaultCapacity() {
        int before = FAILURES.size();
        expect("a fresh vault starts with 9 slots and 9 per slot",
            VaultMath.slotCount(0) == 9 && VaultMath.capacityPerSlot(0) == 9);
        expect("each pod level adds nine slots",
            VaultMath.slotCount(1) == 18 && VaultMath.slotCount(2) == 27
                && VaultMath.slotCount(3) == 36);
        expect("raw item capacity grows with the pod level",
            VaultMath.totalCapacity(3) > VaultMath.totalCapacity(2)
                && VaultMath.totalCapacity(2) > VaultMath.totalCapacity(1));
        expect("capacity is capped and clamps hostile save values",
            VaultMath.slotCount(99) == VaultMath.MAX_SLOTS
                && VaultMath.slotCount(-5) == VaultMath.BASE_SLOTS
                && VaultMath.clampLevel(99) == VaultMath.MAX_POD_LEVEL);
        expect("loading an oversized save never shrinks the vault",
            VaultMath.loadSlotCount(36, 0) == 36 && VaultMath.loadSlotCount(0, 2) == 27);
        note("vault capacity curve and save-load clamping", before);
    }

    // ---- bosses ----------------------------------------------------------

    /**
     * Every boss must advertise every phase it can reach. The original boss code fired each
     * ability on a silent timer, so this asserts the data that makes a fight readable rather
     * than restating a hardcoded table.
     */
    private static void checkBossTelegraphs() {
        int before = FAILURES.size();
        expect("all eleven bosses are known to the archetype table",
            BossArchetypes.ids().size() == 11);
        for (String bossId : BossArchetypes.ids()) {
            int phases = BossArchetypes.phases(bossId).length;
            if (phases < 3) {
                FAILURES.add("boss " + bossId + " has only " + phases + " phase(s)");
            }
            for (int phase = 0; phase < phases; phase++) {
                BossTelegraph.Profile profile = BossTelegraph.profile(bossId, phase);
                if (profile == null) {
                    FAILURES.add("boss " + bossId + " phase " + phase + " has no telegraph");
                    continue;
                }
                if (!profile.isReadable()) {
                    FAILURES.add("boss " + bossId + " phase " + phase
                        + " is not readable (windup " + profile.windupTicks
                        + ", cooldown " + profile.cooldownTicks + ")");
                }
                if (profile.particle == null || profile.particle.isEmpty()) {
                    FAILURES.add("boss " + bossId + " phase " + phase + " has no warning particle");
                }
            }
        }
        expect("an unknown boss still gets a fallback telegraph",
            BossTelegraph.profile("not_a_boss", 0) != null);
        expect("a phase beyond the authored table falls back instead of going silent",
            BossTelegraph.profile("ironbound_warden", 99) != null);
        note("boss phase telegraph data for all eleven bosses", before);
    }

    // ---- weapon overhaul (tempering) -------------------------------------

    /**
     * The tempering furnace swaps a weapon's item instance. That is the only operation in the
     * mod that can destroy a player's enchantments, so its rules are asserted here against the
     * same {@code WeaponUpgrade} code the machine calls.
     */
    private static void checkWeaponUpgradeRules() {
        int before = FAILURES.size();
        expect("only upward tiers are upgrades",
            OverhaulRules.isUpgrade(MexMaterial.IRON, MexMaterial.STEEL)
                && !OverhaulRules.isUpgrade(MexMaterial.STEEL, MexMaterial.IRON));
        expect("a tier is not an upgrade of itself",
            !OverhaulRules.isUpgrade(MexMaterial.IRON, MexMaterial.IRON));
        expect("wood can climb all the way to netherite in tier order",
            OverhaulRules.rank(MexMaterial.WOOD) < OverhaulRules.rank(MexMaterial.NETHERITE));
        expect("gold is a side-grade, so it is outside the overhaul order",
            OverhaulRules.rank(MexMaterial.GOLD) < 0
                && !OverhaulRules.isUpgrade(MexMaterial.STEEL, MexMaterial.GOLD));
        expect("every base material can be re-forged upwards",
            OverhaulRules.isUpgrade(MexMaterial.WOOD, MexMaterial.FLINT)
                && OverhaulRules.isUpgrade(MexMaterial.BRONZE, MexMaterial.IRON)
                && OverhaulRules.isUpgrade(MexMaterial.DIAMOND, MexMaterial.NETHERITE));
        expect("reforge level is capped", OverhaulRules.MAX_LEVEL == 3);
        expect("level gate refuses a maxed weapon",
            OverhaulRules.allowsLevel(0) && OverhaulRules.allowsLevel(OverhaulRules.MAX_LEVEL - 1)
                && !OverhaulRules.allowsLevel(OverhaulRules.MAX_LEVEL));
        expect("re-forge level advances by exactly one and clamps",
            OverhaulRules.nextLevel(0) == 1 && OverhaulRules.nextLevel(2) == 3
                && OverhaulRules.nextLevel(3) == 3 && OverhaulRules.nextLevel(-4) == 1);
        expect("aether is outside the overhaul order",
            OverhaulRules.rank(MexMaterial.AETHER) < 0
                && !OverhaulRules.isUpgrade(MexMaterial.DIAMOND, MexMaterial.AETHER));
        note("weapon overhaul tier rules", before);
    }

    // ---- combat maths (enchantments, momentum, elytra) -------------------

    /**
     * Vanilla enchantment values, checked against the real {@code CombatMath} rather than
     * restating them: if a later edit drops Sharpness or applies both Smite and Bane to the
     * same target, these assertions fail.
     */
    private static void checkEnchantmentDamage() {
        int before = FAILURES.size();
        expect("no enchantments gives no bonus",
            CombatMath.enchantmentDamageBonus(0, 0, 0, true, true) == 0.0F);
        expect("sharpness I gives +1.0", near(CombatMath.enchantmentDamageBonus(1, 0, 0, false, false), 1.0F));
        expect("sharpness V gives +3.0", near(CombatMath.enchantmentDamageBonus(5, 0, 0, false, false), 3.0F));
        expect("smite V gives +12.5 on undead",
            near(CombatMath.enchantmentDamageBonus(0, 5, 0, true, false), 12.5F));
        expect("smite V gives nothing on a plain mob",
            near(CombatMath.enchantmentDamageBonus(0, 5, 0, false, false), 0.0F));
        expect("bane V gives +12.5 on arthropods",
            near(CombatMath.enchantmentDamageBonus(0, 0, 5, false, true), 12.5F));
        expect("bane V gives nothing on undead",
            near(CombatMath.enchantmentDamageBonus(0, 0, 5, true, false), 0.0F));
        expect("sharpness + smite both apply when both are present (the anvil prevents this)",
            near(CombatMath.enchantmentDamageBonus(3, 4, 0, true, false), 2.0F + 10.0F));
        expect("fire aspect II burns for 8 seconds", CombatMath.fireAspectSeconds(2) == 8);
        expect("fire aspect 0 does not burn", CombatMath.fireAspectSeconds(0) == 0);
        expect("knockback II pushes for 1.0", near(CombatMath.knockbackFromLevel(2), 1.0F));
        note("enchantment damage, fire aspect and knockback values", before);
    }

    private static void checkMomentumAndSituationalBonuses() {
        int before = FAILURES.size();
        expect("momentum does nothing at rest",
            CombatMath.momentumBonus(0.0D, 3, 1.0F) == 0.0D);
        expect("momentum scales with speed",
            CombatMath.momentumBonus(0.30D, 2, 1.0F) > CombatMath.momentumBonus(0.10D, 2, 1.0F));
        expect("momentum pays more at full charge",
            CombatMath.momentumBonus(0.30D, 2, 1.0F) > CombatMath.momentumBonus(0.30D, 2, 0.2F));
        expect("momentum II at full speed is under +2 damage",
            CombatMath.momentumBonus(0.30D, 2, 1.0F) < 2.0D);
        expect("counter pays nothing without a fresh wound",
            CombatMath.counterBonus(Integer.MAX_VALUE, 2, 1.0F) == 0.0D);
        expect("counter decays with the age of the wound",
            CombatMath.counterBonus(5, 2, 1.0F) > CombatMath.counterBonus(40, 2, 1.0F));
        expect("counter expires after three seconds",
            CombatMath.counterBonus(61, 2, 1.0F) == 0.0D);
        expect("tidal is strongest in water, half in rain, nothing dry",
            CombatMath.tidalBonus(3, true, false) > CombatMath.tidalBonus(3, false, true)
                && CombatMath.tidalBonus(3, false, true) > 0.0D
                && CombatMath.tidalBonus(3, false, false) == 0.0D);
        note("momentum, counter and tidal bonuses", before);
    }

    private static void checkElytraDive() {
        int before = FAILURES.size();
        expect("elytra hovering is not a dive",
            !CombatMath.isElytraWorthBonus(0.05D, 0.0D) && CombatMath.elytraMultiplier(0.05D, 0.0D, 3, 1.0F) == 1.0D);
        expect("elytra dive counts", CombatMath.isElytraWorthBonus(0.45D, 0.5D));
        expect("elytra multiplier is capped at 1.9",
            CombatMath.elytraMultiplier(3.0D, 3.0D, 3, 1.0F) <= 1.9D);
        expect("elytra flat bonus is capped at 7",
            CombatMath.elytraFlatBonus(3.0D, 3.0D, 3, 1.0F) <= CombatMath.ELYTRA_MAX_BONUS);
        expect("skydive levels add value",
            CombatMath.elytraMultiplier(0.8D, 0.6D, 3, 1.0F) > CombatMath.elytraMultiplier(0.8D, 0.6D, 0, 1.0F));
        expect("a steeper dive hits harder than a shallow one",
            CombatMath.elytraFlatBonus(0.9D, 1.1D, 1, 1.0F) > CombatMath.elytraFlatBonus(0.9D, 0.1D, 1, 1.0F));
        expect("elytra cooldown is longer than a normal cooldown",
            CombatMath.ELYTRA_COOLDOWN_TICKS >= 20);
        note("elytra dive multipliers, caps and cooldown", before);
    }

    private static void checkSprintAndReachCaps() {
        int before = FAILURES.size();
        expect("sprint bonus is capped", CombatMath.sprintBonus(5.0D) <= 0.42D * 11.0D + 0.0001D);
        expect("reach never exceeds 6.5", CombatMath.reachFor(4.0D, 1.0F) <= 6.5D);
        expect("reach grows with charge",
            CombatMath.reachFor(3.0D, 1.0F) > CombatMath.reachFor(3.0D, 0.0F));
        expect("charge factor rises monotonically",
            CombatMath.chargeFactor(0.2F) < CombatMath.chargeFactor(0.6F)
                && CombatMath.chargeFactor(0.6F) < CombatMath.chargeFactor(1.0F));
        expect("charge ticks map to 0..1",
            CombatMath.chargeFromTicks(0) == 0.0F && CombatMath.chargeFromTicks(100) == 1.0F);
        expect("armour penetration stays under 85%",
            CombatMath.armorPenetration(0.9D, 10) <= 0.85D);
        expect("piercing levels add penetration",
            CombatMath.armorPenetration(0.2D, 3) > CombatMath.armorPenetration(0.2D, 0));
        note("sprint, reach, charge and penetration caps", before);
    }

    private static void checkCooldowns() {
        int before = FAILURES.size();
        for (WeaponFamily family : WeaponFamily.values()) {
            for (MexMaterial material : MexMaterial.values()) {
                int ticks = CombatMath.cooldownTicks(family.getCooldownTicks(),
                    material.getSpeedFactor());
                if (ticks < 4 || ticks > 60) {
                    FAILURES.add("cooldown out of range for " + family.getId() + "/"
                        + material.getId() + ": " + ticks);
                }
            }
        }
        expect("a tap cooldown is short but never free",
            CombatMath.hitCooldownFor(30) >= 4 && CombatMath.hitCooldownFor(30) <= 20);
        note("cooldown ranges for all families and materials", before);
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

    private static void expect(String what, boolean condition) {
        if (!condition) {
            FAILURES.add("combat: " + what);
        }
    }

    private static boolean near(double actual, double expected) {
        return Math.abs(actual - expected) < 0.0001D;
    }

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
