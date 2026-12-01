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

    private String previewFamily = "spear";
    private String previewMaterial = "iron";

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
        boolean assembling = world != null && !world.isRemote && canAssemble();
        updateLitState(assembling);
        if (assembling) {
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
        ItemStack head = items.get(SLOT_HEAD);
        if (head.isEmpty() || head.getItem() != MexItems.WEAPON_HEAD.get()) {
            return false;
        }
        ItemStack output = items.get(SLOT_OUTPUT);
        if (!output.isEmpty() && output.getCount() >= output.getMaxStackSize()) {
            return false;
        }
        return true;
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
            return MexMaterial.byId(head.getTag().getString("MexMaterial"));
        }
        return MexMaterial.byId(previewMaterial);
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

    private void finishAssembly() {
        WeaponFamily family = resolveFamily();
        MexMaterial material = resolveMaterial();
        int quality = computeQuality();
        float partQuality = 0.6F + 0.4F * (quality / 100.0F);
        WeaponStats stats = WeaponStats.compute(family, material, partQuality);
        Item item = ForgeRegistries.ITEMS.getValue(
            new net.minecraft.util.ResourceLocation("mex", material.getId() + "_" + family.getId()));
        ItemStack result;
        if (item == null) {
            result = new ItemStack(MexItems.weapon(WeaponFamily.SPEAR, MexMaterial.IRON).get());
        } else {
            result = new ItemStack(item);
        }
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
        for (int slot : new int[] { SLOT_HEAD, SLOT_SHAFT, SLOT_GRIP, SLOT_BINDING, SLOT_WEIGHT }) {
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

    /**
     * Index of a material inside the craftable line, so the client can rebuild the
     * preview selection from one synced integer.
     */
    public static int materialIndex(MexMaterial material) {
        MexMaterial[] materials = MexItems.CRAFTABLE_MATERIALS;
        for (int i = 0; i < materials.length; i++) {
            if (materials[i] == material) {
                return i;
            }
        }
        return 0;
    }

    public static MexMaterial materialAt(int index) {
        MexMaterial[] materials = MexItems.CRAFTABLE_MATERIALS;
        if (index < 0 || index >= materials.length) {
            return MexMaterial.IRON;
        }
        return materials[index];
    }

    /**
     * The Assembly Station has no tile entity on the client, so the preview selection
     * and the rolled quality travel through the container's synced int array.
     */
    @Override
    protected int getPreviewField(int index) {
        switch (index) {
            case 0: return resolveFamily().ordinal();
            case 1: return materialIndex(resolveMaterial());
            case 2: return computeQuality();
            default: return 0;
        }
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
