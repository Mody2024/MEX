package dev.almuddaththir.mex.machine;

/**
 * Heat/quality model shared by the Foundry, Tempering Furnace, and Alloy Smelter.
 *
 * <p>The band determines output quality:</p>
 * <ul>
 *   <li>Too cold: no progress.</li>
 *   <li>Optimal: full progress and a quality bonus.</li>
 *   <li>Overheated: fast progress but a quality penalty and a scrap risk.</li>
 * </ul>
 */
public final class MachineHeat {
    public static final int COLD = 0;
    public static final int WARMING = 1;
    public static final int OPTIMAL = 2;
    public static final int HOT = 3;
    public static final int OVERHEATED = 4;

    private int heat;
    private int maxHeat = 1200;

    public int getHeat() {
        return heat;
    }

    public int getMaxHeat() {
        return maxHeat;
    }

    public void setMaxHeat(int maxHeat) {
        this.maxHeat = Math.max(200, maxHeat);
    }

    public void addHeat(int amount) {
        this.heat = Math.max(0, Math.min(maxHeat, this.heat + amount));
    }

    public void cool(int amount) {
        this.heat = Math.max(0, this.heat - amount);
    }

    public int band() {
        double ratio = (double) heat / maxHeat;
        if (ratio < 0.25D) {
            return COLD;
        }
        if (ratio < 0.45D) {
            return WARMING;
        }
        if (ratio <= 0.78D) {
            return OPTIMAL;
        }
        if (ratio <= 0.92D) {
            return HOT;
        }
        return OVERHEATED;
    }

    public float progressMultiplier() {
        switch (band()) {
            case WARMING:
                return 0.6F;
            case OPTIMAL:
                return 1.0F;
            case HOT:
                return 1.6F;
            case OVERHEATED:
                return 2.0F;
            default:
                return 0.0F;
        }
    }

    /** Quality delta applied per finished item. */
    public int qualityDelta(int timingBonus) {
        switch (band()) {
            case WARMING:
                return -6 + timingBonus;
            case OPTIMAL:
                return 12 + timingBonus;
            case HOT:
                return -2 + timingBonus;
            case OVERHEATED:
                return -22 + timingBonus;
            default:
                return -14;
        }
    }

    /** Chance in [0,1) that an overheated processing step produces slag instead. */
    public float scrapChance() {
        return band() == OVERHEATED ? 0.35F : band() == HOT ? 0.08F : 0.0F;
    }

    public String bandTranslationKey() {
        switch (band()) {
            case WARMING: return "machine.mex.heat.warming";
            case OPTIMAL: return "machine.mex.heat.optimal";
            case HOT: return "machine.mex.heat.hot";
            case OVERHEATED: return "machine.mex.heat.overheated";
            default: return "machine.mex.heat.cold";
        }
    }

    public void write(net.minecraft.nbt.CompoundNBT tag) {
        tag.putInt("Heat", heat);
        tag.putInt("MaxHeat", maxHeat);
    }

    public void read(net.minecraft.nbt.CompoundNBT tag) {
        heat = tag.getInt("Heat");
        maxHeat = Math.max(200, tag.getInt("MaxHeat"));
    }
}
