package dev.almuddaththir.mex.machine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;

/**
 * A data-defined machine recipe: one or two inputs, an optional catalyst, a process
 * time, a required heat band, and an output with a quality range.
 */
public final class MachineRecipeType {
    public final String id;
    public final ItemStack inputA;
    public final ItemStack inputB;
    public final ItemStack output;
    public final int processTicks;
    public final int minHeatBand;
    public final int minQuality;
    public final int maxQuality;
    public final float experience;

    public MachineRecipeType(String id, ItemStack inputA, ItemStack inputB, ItemStack output,
                             int processTicks, int minHeatBand, int minQuality, int maxQuality,
                             float experience) {
        this.id = id;
        this.inputA = inputA;
        this.inputB = inputB;
        this.output = output;
        this.processTicks = processTicks;
        this.minHeatBand = minHeatBand;
        this.minQuality = minQuality;
        this.maxQuality = maxQuality;
        this.experience = experience;
    }

    /**
     * Matches item type and the required input amount. A recipe with no second
     * ingredient requires the secondary slot to be empty so one-input recipes cannot
     * silently consume a different item from that slot.
     */
    public boolean matches(ItemStack slotA, ItemStack slotB) {
        if (!matchesOne(slotA, inputA)) {
            return false;
        }
        if (inputB.isEmpty()) {
            return slotB.isEmpty();
        }
        return matchesOne(slotB, inputB);
    }

    private static boolean matchesOne(ItemStack stack, ItemStack expected) {
        return !stack.isEmpty() && stack.getItem() == expected.getItem()
            && stack.getCount() >= expected.getCount();
    }

    /**
     * Builds the finished stack.
     *
     * @param quality rolled quality
     * @param materialId optional weapon-head material stamped onto the result; without it a
     *     part carries no material and every assembly falls back to the preview material
     */
    public ItemStack createOutput(int quality, String materialId) {
        ItemStack stack = output.copy();
        int clamped = Math.max(minQuality, Math.min(maxQuality, quality));
        net.minecraft.nbt.CompoundNBT tag = stack.getOrCreateTag();
        tag.putInt("MexQuality", clamped);
        if (materialId != null && !materialId.isEmpty()) {
            tag.putString("MexMaterial", materialId);
        }
        if (stack.getMaxDamage() > 0) {
            float factor = 0.55F + 0.45F * (clamped / 100.0F);
            stack.setDamage((int) (stack.getMaxDamage() * (1.0F - factor)));
        }
        return stack;
    }

    public ItemStack createOutput(int quality) {
        return createOutput(quality, null);
    }

    public static List<MachineRecipeType> none() {
        return new ArrayList<>();
    }
}
