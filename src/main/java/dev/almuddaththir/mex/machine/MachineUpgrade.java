package dev.almuddaththir.mex.machine;

/**
 * Machine upgrade modules. Installed modules change machine behaviour; they are real
 * gameplay items rather than decoration, and each has a trade-off so the choice matters.
 */
public enum MachineUpgrade {
    /** +40% processing speed, +25% heat build-up (risks overheating). */
    SPEED_COIL("speed_coil", 1.40F, 1.25F, 1.0F, 0.0F),
    /** Halves heat build-up, -15% speed. */
    HEAT_SINK("heat_sink", 0.85F, 0.50F, 1.0F, 0.0F),
    /** +12 base output quality, -10% speed. */
    PRECISION_LENS("precision_lens", 0.90F, 1.0F, 1.15F, 12.0F),
    /** Consumes 30% less fuel, no speed change. */
    EFFICIENCY_CORE("efficiency_core", 1.0F, 1.0F, 1.0F, 0.0F),
    /** +1 parallel output slot chance (bonus output). */
    OUTPUT_EXPANDER("output_expander", 0.95F, 1.10F, 1.0F, 0.0F);

    private final String id;
    private final float speedFactor;
    private final float heatFactor;
    private final float qualityFactor;
    private final float qualityFlat;

    MachineUpgrade(String id, float speedFactor, float heatFactor, float qualityFactor,
                   float qualityFlat) {
        this.id = id;
        this.speedFactor = speedFactor;
        this.heatFactor = heatFactor;
        this.qualityFactor = qualityFactor;
        this.qualityFlat = qualityFlat;
    }

    public String getId() {
        return id;
    }

    public String getTranslationKey() {
        return "item.mex." + id;
    }

    public float getSpeedFactor() {
        return speedFactor;
    }

    public float getHeatFactor() {
        return heatFactor;
    }

    public float getQualityFactor() {
        return qualityFactor;
    }

    public float getQualityFlat() {
        return qualityFlat;
    }

    /** Fuel multiplier; the efficiency core is the only module that saves fuel. */
    public float getFuelFactor() {
        return this == EFFICIENCY_CORE ? 0.7F : 1.0F;
    }

    public boolean isBonusOutput() {
        return this == OUTPUT_EXPANDER;
    }

    public static MachineUpgrade byId(String id) {
        for (MachineUpgrade upgrade : values()) {
            if (upgrade.id.equals(id)) {
                return upgrade;
            }
        }
        return null;
    }
}
