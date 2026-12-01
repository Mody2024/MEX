package dev.almuddaththir.mex.entity;

/**
 * Per-creature tuning data. Every MEX creature is instantiated from an archetype, so
 * stats, drops, and behaviour flags are data rather than duplicated code.
 */
public final class MobArchetype {
    public final String id;
    public final String displayKey;
    public final double health;
    public final double damage;
    public final double speed;
    public final double followRange;
    public final double width;
    public final double height;
    public final int experience;
    public final Behaviour behaviour;
    public final String dropItemId;
    public final int dropMin;
    public final int dropMax;
    public final int primaryColor;
    public final int accentColor;
    public final String bodyShape;

    public MobArchetype(String id, double health, double damage, double speed, double followRange,
                        double width, double height, int experience, Behaviour behaviour,
                        String dropItemId, int dropMin, int dropMax,
                        int primaryColor, int accentColor, String bodyShape) {
        this.id = id;
        this.displayKey = "entity.mex." + id;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.followRange = followRange;
        this.width = width;
        this.height = height;
        this.experience = experience;
        this.behaviour = behaviour;
        this.dropItemId = dropItemId;
        this.dropMin = dropMin;
        this.dropMax = dropMax;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
        this.bodyShape = bodyShape;
    }

    public enum Behaviour {
        /** Walks and melee-swings. */
        MELEE,
        /** Ranged attacker: keeps distance and fires projectiles. */
        RANGED,
        /** Fast leaper with a pounce attack. */
        LEAPER,
        /** Slow tank with heavy knockback and high armour. */
        TANK,
        /** Burrows and ambushes from the ground. */
        BURROWER,
        /** Floats and strafes while attacking. */
        FLYER,
        /** Explodes or erupts on death / low health. */
        BERSERKER,
        /** Summons reinforcements. */
        SUMMONER
    }

    public String getDisplayKey() {
        return displayKey;
    }
}
