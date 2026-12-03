package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.container.AssemblerContainer;
import dev.almuddaththir.mex.item.MexMeleeWeaponItem;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.registry.MexItems;
import dev.almuddaththir.mex.registry.MexTiles;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The Assembly Station: the real modular weapon-building machine.
 *
 * <p>Slot layout:</p>
 * <pre>
 * 0 head part, 1 shaft part, 2 grip part, 3 binding, 4 balance weight,
 * 5 attachment, 6 output
 * </pre>
 *
 * <p>Each part carries a material tag (written by the Grinder/Foundry). The final
 * weapon is built from the family chosen by the head and the materials of every part,
 * and its quality is the weighted average of the parts, clamped by the station's own
 * heat band. All stats come from {@link WeaponStats}, so the preview and the produced
 * item can never disagree.</p>
 */
public final class TileAssembler extends TileMachineBase {
    public static final int SLOT_HEAD = 0;
    public static final int SLOT_SHAFT = 1;
    public static final int SLOT_GRIP = 2;
    public static final int SLOT_BINDING = 3;
    public static final int SLOT_WEIGHT = 4;
    public static final int SLOT_ATTACHMENT = 5;
    public static final int SLOT_OUTPUT = 6;
    private static final int ASSEMBLY_TICKS = 120;

    /** Resolved output items per family/material; null values are cached misses. */
    private static final java.util.Map<WeaponFamily, java.util.Map<MexMaterial, Item>> RESULT_CACHE =
        new java.util.EnumMap<>(WeaponFamily.class);

    private String previewFamily = "spear";
    private String previewMaterial = "iron";

    /**
     * Preview family/material as synced values so the GUI can show the same preview the
     * server will assemble. The client never holds a tile reference, so this is the only
     * way the buttons and the rotating preview can reflect the real selection.
     */
    private final net.minecraft.util.IIntArray previewFields = new net.minecraft.util.IIntArray() {
        @Override
        public int get(int index) {
            switch (index) {
                case 0: return resolveFamily().ordinal();
                case 1: return materialIndex(resolveMaterial());
                default: return 0;
            }
        }

        @Override
        public void set(int index, int value) {
            // Read-only on the server; the client writes into its own mirror.
        }

        @Override
        public int size() {
            return 2;
        }
    };

    @Override
    public net.minecraft.util.IIntArray getExtraFields() {
        return previewFields;
    }

    public static int materialIndex(MexMaterial material) {
        MexMaterial[] materials = MexItems.CRAFTABLE_MATERIALS;
        for (int i = 0; i < materials.length; i++) {
            if (materials[i] == material) {
                return i;
            }
        }
        return 0;
    }

    public static WeaponFamily familyAt(int ordinal) {
        WeaponFamily[] families = WeaponFamily.values();
        return ordinal >= 0 && ordinal < families.length ? families[ordinal] : WeaponFamily.SPEAR;
    }

    public static MexMaterial materialAt(int index) {
        MexMaterial[] materials = MexItems.CRAFTABLE_MATERIALS;
        return index >= 0 && index < materials.length ? materials[index] : MexMaterial.IRON;
    }

    public TileAssembler() {
        super(MexTiles.ASSEMBLER.get(), 7);
        heat.setMaxHeat(1000);
    }

    @Override
    public String getQuestMachineId() {
        return "assembler";
    }

    public String getMachineId() {
        return MachineRecipes.ASSEMBLY;
    }

    @Override
    protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.mex.assembler");
    }

    @Override
    protected Container createContainer(int windowId, PlayerInventory inventory) {
        return new AssemblerContainer(windowId, inventory, this);
    }

    @Override
    protected int getOutputSlot() {
        return SLOT_OUTPUT;
    }

    @Override
    protected int getInputSlotCount() {
        // Only the six component slots are consumed; the output slot is excluded.
        return 6;
    }

    @Override
    protected boolean isCatalystSlot(int slot) {
        return slot == SLOT_ATTACHMENT || slot == SLOT_BINDING;
    }

    @Override
    protected boolean hasFuel() {
        return false;
    }

    @Override
    protected int getHeatPerTick() {
        return 0;
    }

    @Override
    protected int getCoolPerTick() {
        return 2;
    }

    @Override
    public void tick() {
        // The station needs no fuel; it heats while assembling.
        if (world != null && !world.isRemote && canAssemble()) {
            heat.addHeat(2);
            if (heat.getHeat() > heat.getMaxHeat()) {
                heat.addHeat(heat.getMaxHeat() - heat.getHeat());
            }
            progress += 2;
            totalProgress = ASSEMBLY_TICKS;
            if (progress >= ASSEMBLY_TICKS) {
                progress = 0;
                finishAssembly();
            }
        } else {
            heat.cool(2);
            if (progress > 0) {
                progress = Math.max(0, progress - 1);
            }
        }
        if (world != null && world.getGameTime() % 20L == 0L) {
            markDirty();
        }
    }

    public boolean canAssemble() {
        // Hot path: called every tick, so it must not allocate.
        for (int slot = 0; slot <= SLOT_ATTACHMENT; slot++) {
            // Binding and attachment are catalysts, but they must still be present.
            if (items.get(slot).isEmpty()) {
                return false;
            }
        }
        ItemStack result = buildResult();
        if (result.isEmpty()) {
            return false;
        }
        ItemStack output = items.get(SLOT_OUTPUT);
        return output.isEmpty() || canMergeOutput(output, result);
    }

    /** Slots that still need a component before assembly can start (GUI/debug helper). */
    public java.util.List<Integer> missingParts() {
        java.util.List<Integer> missing = new java.util.ArrayList<>();
        for (int slot = 0; slot <= SLOT_ATTACHMENT; slot++) {
            if (items.get(slot).isEmpty()) {
                missing.add(slot);
            }
        }
        return missing;
    }

    public WeaponFamily resolveFamily() {
        ItemStack head = items.get(SLOT_HEAD);
        if (!head.isEmpty() && head.hasTag() && head.getTag().contains("MexFamily")) {
            return WeaponFamily.byId(head.getTag().getString("MexFamily"));
        }
        return WeaponFamily.byId(previewFamily);
    }

    public MexMaterial resolveMaterial() {
        ItemStack head = items.get(SLOT_HEAD);
        if (!head.isEmpty() && head.hasTag() && head.getTag().contains("MexMaterial")) {
            // Grinder heads stamp the finished item's registry id (e.g. "minecraft:gold_ingot");
            // older heads may carry the bare material id. Accept both.
            String stamped = head.getTag().getString("MexMaterial");
            int colon = stamped.indexOf(':');
            String path = colon >= 0 ? stamped.substring(colon + 1) : stamped;
            if (path.endsWith("_ingot")) {
                path = path.substring(0, path.length() - "_ingot".length());
            }
            MexMaterial fromStamp = materialFromPath(path);
            if (fromStamp != null) {
                return fromStamp;
            }
        }
        return MexMaterial.byId(previewMaterial);
    }

    /**
     * Maps a stamped registry path to a weapon material. Handles the raw item names used as
     * grinder head inputs (oak_planks, cobblestone, flint, diamonds) as well as ingots.
     */
    private static MexMaterial materialFromPath(String path) {
        MexMaterial direct = MexMaterial.byIdOrNull(path);
        if (direct != null) {
            return direct;
        }
        switch (path) {
            case "oak_planks":
            case "planks": return MexMaterial.WOOD;
            case "cobblestone":
            case "stone": return MexMaterial.STONE;
            case "diamond": return MexMaterial.DIAMOND;
            case "netherite_ingot": return MexMaterial.NETHERITE;
            default: return MexMaterial.byIdOrNull(path.replace("minecraft:", ""));
        }
    }

    /** Live quality preview used by the GUI and by finishAssembly. */
    public int computeQuality() {
        int total = 0;
        int count = 0;
        int[] weights = { 40, 20, 15, 8, 10, 7 };
        for (int i = 0; i < 6; i++) {
            ItemStack part = items.get(i);
            if (part.isEmpty()) {
                continue;
            }
            int partQuality = part.hasTag() ? Math.max(1, part.getTag().getInt("MexQuality")) : 30;
            total += partQuality * weights[i];
            count += weights[i];
        }
        int base = count == 0 ? 20 : total / count;
        return Math.max(1, Math.min(100, base + heat.qualityDelta(0)));
    }

    /**
     * Result this station would produce right now. Returns {@link ItemStack#EMPTY} when the
     * family/material combination is not a registered weapon, so a missing item can never
     * silently become an unrelated one.
     */
    public ItemStack buildResult() {
        Item item = resolveResultItem(resolveFamily(), resolveMaterial());
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /**
     * Registry lookup for one family/material pair. Cached because {@link #canAssemble()}
     * runs every tick and the combination only changes when a part is swapped.
     */
    private static Item resolveResultItem(WeaponFamily family, MexMaterial material) {
        java.util.Map<MexMaterial, Item> byMaterial = RESULT_CACHE.get(family);
        if (byMaterial == null) {
            byMaterial = new java.util.EnumMap<>(MexMaterial.class);
            RESULT_CACHE.put(family, byMaterial);
        }
        if (byMaterial.containsKey(material)) {
            return byMaterial.get(material);
        }
        Item item = ForgeRegistries.ITEMS.getValue(
            new net.minecraft.util.ResourceLocation("mex", material.getId() + "_" + family.getId()));
        byMaterial.put(material, item);
        return item;
    }

    private void finishAssembly() {
        WeaponFamily family = resolveFamily();
        MexMaterial material = resolveMaterial();
        ItemStack result = buildResult();
        if (result.isEmpty()) {
            // Nothing valid to make: stop instead of emitting a mismatched weapon.
            progress = 0;
            return;
        }
        int quality = computeQuality();
        float partQuality = 0.6F + 0.4F * (quality / 100.0F);
        WeaponStats stats = WeaponStats.compute(family, material, partQuality);
        CompoundNBT tag = result.getOrCreateTag();
        tag.putInt("MexQuality", quality);
        tag.putString("MexFamily", family.getId());
        tag.putString("MexMaterial", material.getId());
        tag.putDouble("MexDamage", stats.attackDamage);
        tag.putDouble("MexReach", stats.reach);
        if (result.getMaxDamage() > 0) {
            result.setDamage(Math.max(0, (int) (result.getMaxDamage() * (1.0F - partQuality) * 0.35F)));
        }
        addOrDropOutput(result);
        // Binding is a reusable catalyst; every other component slot is spent.
        for (int slot : new int[] { SLOT_HEAD, SLOT_SHAFT, SLOT_GRIP, SLOT_WEIGHT, SLOT_ATTACHMENT }) {
            ItemStack part = items.get(slot);
            if (!part.isEmpty()) {
                part.shrink(1);
                if (part.getCount() <= 0) {
                    items.set(slot, ItemStack.EMPTY);
                }
            }
        }
        quality = computeQuality();
        if (world != null) {
            world.playSound(null, pos, net.minecraft.util.SoundEvents.BLOCK_ANVIL_USE,
                net.minecraft.util.SoundCategory.BLOCKS, 0.7F, 1.1F);
        }
        markDirty();
    }

    // ---- Preview selection used by the GUI buttons -----------------------

    public String getPreviewFamily() {
        return previewFamily;
    }

    public String getPreviewMaterial() {
        return previewMaterial;
    }

    public void cycleFamily(int direction) {
        WeaponFamily[] families = WeaponFamily.values();
        int index = resolveFamily().ordinal();
        index = (index + direction + families.length) % families.length;
        previewFamily = families[index].getId();
        markDirty();
    }

    public void cycleMaterial(int direction) {
        MexMaterial[] materials = MexItems.CRAFTABLE_MATERIALS;
        int index = 0;
        for (int i = 0; i < materials.length; i++) {
            if (materials[i] == resolveMaterial()) {
                index = i;
                break;
            }
        }
        index = (index + direction + materials.length) % materials.length;
        previewMaterial = materials[index].getId();
        markDirty();
    }

    /** Live stat snapshot for the GUI, computed from the current parts. */
    public WeaponStats previewStats() {
        return WeaponStats.compute(resolveFamily(), resolveMaterial(),
            0.6F + 0.4F * (computeQuality() / 100.0F));
    }

    @Override
    public CompoundNBT write(CompoundNBT compound) {
        super.write(compound);
        compound.putString("PreviewFamily", previewFamily);
        compound.putString("PreviewMaterial", previewMaterial);
        return compound;
    }

    @Override
    public void read(net.minecraft.block.BlockState state, CompoundNBT compound) {
        super.read(state, compound);
        previewFamily = compound.getString("PreviewFamily");
        previewMaterial = compound.getString("PreviewMaterial");
        if (previewFamily.isEmpty()) {
            previewFamily = "spear";
        }
        if (previewMaterial.isEmpty()) {
            previewMaterial = "iron";
        }
    }

    @SuppressWarnings("unused")
    private static boolean isMexWeapon(ItemStack stack) {
        return stack.getItem() instanceof MexMeleeWeaponItem;
    }
}
