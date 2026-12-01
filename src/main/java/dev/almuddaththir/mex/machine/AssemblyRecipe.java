package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;

/** One assembleable weapon: family + material, with a material cost and base quality. */
public final class AssemblyRecipe {
    public final WeaponFamily family;
    public final MexMaterial material;
    public final int headCost;
    public final int shaftCost;
    public final int baseQuality;

    public AssemblyRecipe(WeaponFamily family, MexMaterial material, int headCost, int shaftCost,
                          int baseQuality) {
        this.family = family;
        this.material = material;
        this.headCost = headCost;
        this.shaftCost = shaftCost;
        this.baseQuality = baseQuality;
    }

    public String getId() {
        return material.getId() + "_" + family.getId();
    }
}
