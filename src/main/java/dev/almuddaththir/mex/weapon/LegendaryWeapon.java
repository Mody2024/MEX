package dev.almuddaththir.mex.weapon;

import dev.almuddaththir.mex.material.MexMaterial;
import java.util.Arrays;
import java.util.List;

/**
 * Legendary weapons: unique artifacts with fixed stats, lore and an always-on ability.
 *
 * <p>Each one is deliberately distinct rather than a stat-stick upgrade: they trade a
 * drawback against a strong ability so they stay interesting at every tier.</p>
 */
public final class LegendaryWeapon {
    public final String id;
    public final WeaponFamily family;
    public final MexMaterial material;
    public final String abilityKey;
    public final Ability ability;
    public final float damageBonus;
    public final float reachBonus;
    public final int durabilityBonus;
    public final String loreKey;

    public enum Ability {
        /** Hits chain a small amount of damage to nearby enemies. */
        CHAIN_LIGHTNING("chain_lightning"),
        /** Striking sets the target alight and burns longer on crits. */
        EMBER_EDGE("ember_edge"),
        /** Killing a target grants brief speed and strength. */
        BLOODRUSH("bloodrush"),
        /** Successful hits restore durability instead of consuming it. */
        EVERLASTING("everlasting"),
        /** Armor penetration is doubled against targets at full health. */
        FIRST_STRIKE("first_strike"),
        /** Every third hit staggers everything in a small radius. */
        QUAKE("quake"),
        /** Struck targets cannot teleport or flee for two seconds. */
        BINDING("binding"),
        /** Landing a charged thrust pulls the user forward instead of pushing back. */
        VOIDSTEP("voidstep");

        private final String id;

        Ability(String id) {
            this.id = id;
        }

        public String getId() {
            return id;
        }

        public String getTranslationKey() {
            return "legendary.mex.ability." + id;
        }
    }

    public LegendaryWeapon(String id, WeaponFamily family, MexMaterial material, Ability ability,
                           float damageBonus, float reachBonus, int durabilityBonus) {
        this.id = id;
        this.family = family;
        this.material = material;
        this.ability = ability;
        this.abilityKey = ability.getTranslationKey();
        this.damageBonus = damageBonus;
        this.reachBonus = reachBonus;
        this.durabilityBonus = durabilityBonus;
        this.loreKey = "legendary.mex." + id + ".lore";
    }

    public String getItemName() {
        return "legendary_" + id;
    }

    public String getTranslationKey() {
        return "item.mex.legendary_" + id;
    }

    /** The full legendary set, one per weapon family. */
    public static final List<LegendaryWeapon> ALL = Arrays.asList(
        new LegendaryWeapon("stormpiercer", WeaponFamily.SPEAR, MexMaterial.STEEL,
            Ability.CHAIN_LIGHTNING, 2.5F, 0.35F, 260),
        new LegendaryWeapon("emberfang", WeaponFamily.DAGGER, MexMaterial.STEEL,
            Ability.EMBER_EDGE, 1.5F, 0.0F, 180),
        new LegendaryWeapon("crimson_needle", WeaponFamily.RAPIER, MexMaterial.DIAMOND,
            Ability.BLOODRUSH, 2.0F, 0.1F, 240),
        new LegendaryWeapon("reaper_of_the_long_field", WeaponFamily.GLAIVE, MexMaterial.NETHERITE,
            Ability.QUAKE, 3.0F, 0.5F, 420),
        new LegendaryWeapon("kingsguard", WeaponFamily.HALBERD, MexMaterial.STEEL,
            Ability.BINDING, 2.5F, 0.3F, 320),
        new LegendaryWeapon("orefinder", WeaponFamily.WAR_PICK, MexMaterial.DIAMOND,
            Ability.FIRST_STRIKE, 2.0F, 0.0F, 300),
        new LegendaryWeapon("widowmaker", WeaponFamily.BATTLEAXE, MexMaterial.NETHERITE,
            Ability.QUAKE, 4.0F, 0.2F, 460),
        new LegendaryWeapon("oathkeeper", WeaponFamily.GREATSWORD, MexMaterial.STEEL,
            Ability.EVERLASTING, 3.5F, 0.4F, 600),
        new LegendaryWeapon("soulchain", WeaponFamily.FLAIL, MexMaterial.NETHERITE,
            Ability.CHAIN_LIGHTNING, 2.0F, 0.25F, 340),
        new LegendaryWeapon("titanfall", WeaponFamily.MACE, MexMaterial.NETHERITE,
            Ability.QUAKE, 4.5F, 0.0F, 380),
        new LegendaryWeapon("returning_echo", WeaponFamily.BOOMERANG, MexMaterial.BRONZE,
            Ability.VOIDSTEP, 1.0F, 0.2F, 180),
        new LegendaryWeapon("skyfall", WeaponFamily.JAVELIN, MexMaterial.DIAMOND,
            Ability.CHAIN_LIGHTNING, 2.0F, 0.2F, 200),
        new LegendaryWeapon("whisperwind", WeaponFamily.THROWING_KNIFE, MexMaterial.STEEL,
            Ability.EMBER_EDGE, 1.0F, 0.0F, 160)
    );

    public static LegendaryWeapon byItemName(String name) {
        for (LegendaryWeapon legendary : ALL) {
            if (legendary.getItemName().equals(name)) {
                return legendary;
            }
        }
        return null;
    }
}
