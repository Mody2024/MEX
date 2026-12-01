package dev.almuddaththir.mex.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.item.ItemStack;

/**
 * A data-defined machine recipe: one or two inputs, a process time, a required heat
 * band, and an output with a quality range.
 *
 * <p>Two optional hooks let a machine express recipes that cannot be written as a
 * fixed item pair without hardcoding them in the tile:</p>
 * <ul>
 *   <li>{@code inputAPredicate} matches a whole class of items (any MEX weapon, any
 *       damageable tool) instead of one exact item.</li>
 *   <li>{@code outputFactory} builds the result from the actual input stack and the
 *       rolled quality (tempering a weapon, engraving a rune, salvaging material).</li>
 * </ul>
 *
 * <p>Matching is count aware: a recipe that needs three copper ingots only fires when
 * the slot really holds three, and {@link #getConsumeA()} / {@link #getConsumeB()}
 * report exactly how many to take, so machines never destroy the player's surplus.</p>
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
    @Nullable
    private final Predicate<ItemStack> inputAPredicate;
    @Nullable
    private final BiFunction<ItemStack, Integer, ItemStack> outputFactory;

    public MachineRecipeType(String id, ItemStack inputA, ItemStack inputB, ItemStack output,
                             int processTicks, int minHeatBand, int minQuality, int maxQuality,
                             float experience) {
        this(id, inputA, inputB, output, processTicks, minHeatBand, minQuality, maxQuality,
            experience, null, null);
    }

    public MachineRecipeType(String id, ItemStack inputA, ItemStack inputB, ItemStack output,
                             int processTicks, int minHeatBand, int minQuality, int maxQuality,
                             float experience, @Nullable Predicate<ItemStack> inputAPredicate,
                             @Nullable BiFunction<ItemStack, Integer, ItemStack> outputFactory) {
        this.id = id;
        this.inputA = inputA == null ? ItemStack.EMPTY : inputA;
        this.inputB = inputB == null ? ItemStack.EMPTY : inputB;
        this.output = output == null ? ItemStack.EMPTY : output;
        this.processTicks = processTicks;
        this.minHeatBand = minHeatBand;
        this.minQuality = minQuality;
        this.maxQuality = maxQuality;
        this.experience = experience;
        this.inputAPredicate = inputAPredicate;
        this.outputFactory = outputFactory;
    }

    /** Convenience factory for a recipe whose input is a class of items. */
    public static MachineRecipeType ofPredicate(String id, Predicate<ItemStack> inputA,
                                                ItemStack inputB, int processTicks, int minHeatBand,
                                                int minQuality, int maxQuality, float experience,
                                                BiFunction<ItemStack, Integer, ItemStack> factory) {
        return new MachineRecipeType(id, ItemStack.EMPTY, inputB, ItemStack.EMPTY, processTicks,
            minHeatBand, minQuality, maxQuality, experience, inputA, factory);
    }

    public boolean matches(ItemStack slotA, ItemStack slotB) {
        if (!matchesA(slotA)) {
            return false;
        }
        if (inputB.isEmpty()) {
            return true;
        }
        return matchesOne(slotB, inputB);
    }

    /** True when the first slot satisfies this recipe's first ingredient. */
    public boolean matchesA(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (inputAPredicate != null) {
            return inputAPredicate.test(stack);
        }
        return matchesOne(stack, inputA);
    }

    private static boolean matchesOne(ItemStack stack, ItemStack expected) {
        return !stack.isEmpty() && stack.getItem() == expected.getItem()
            && stack.getCount() >= Math.max(1, expected.getCount());
    }

    /** How many items the first ingredient really costs. */
    public int getConsumeA() {
        return inputAPredicate != null ? 1 : Math.max(1, inputA.getCount());
    }

    /** How many items the second ingredient really costs (0 when unused). */
    public int getConsumeB() {
        return inputB.isEmpty() ? 0 : Math.max(1, inputB.getCount());
    }

    public boolean hasOutputFactory() {
        return outputFactory != null;
    }

    /**
     * Builds the result stack for a finished process.
     *
     * @param input the stack that was in the first input slot (used by factory recipes)
     * @param quality the rolled quality, already clamped to this recipe's range
     */
    public ItemStack createOutput(ItemStack input, int quality) {
        int clamped = Math.max(minQuality, Math.min(maxQuality, quality));
        if (outputFactory != null) {
            ItemStack result = outputFactory.apply(input == null ? ItemStack.EMPTY : input.copy(), clamped);
            return result == null ? ItemStack.EMPTY : result;
        }
        ItemStack stack = output.copy();
        net.minecraft.nbt.CompoundNBT tag = stack.getOrCreateTag();
        tag.putInt("MexQuality", clamped);
        if (stack.getMaxDamage() > 0) {
            float factor = 0.55F + 0.45F * (clamped / 100.0F);
            stack.setDamage((int) (stack.getMaxDamage() * (1.0F - factor)));
        }
        return stack;
    }

    public static List<MachineRecipeType> none() {
        return new ArrayList<>();
    }
}
