package dev.almuddaththir.mex.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.client.render.WeaponPreviewRenderer;
import dev.almuddaththir.mex.container.AssemblerContainer;
import dev.almuddaththir.mex.machine.TileAssembler;
import dev.almuddaththir.mex.machine.TileMachineBase;
import dev.almuddaththir.mex.material.MexMaterial;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Assembly Station GUI.
 *
 * <p>Renders a genuine rotating 3D weapon built from the current component setup,
 * live stats (damage, speed, reach, weight, armour pen, quality), the assembly
 * progress bar, and buttons to cycle the preview family and material.</p>
 *
 * <p>The client never receives the tile, so the preview selection comes from the
 * synced extra fields and the buttons always ask the server to change it. Clicking
 * used to mutate a null machine reference, which made both buttons do nothing.</p>
 */
public class AssemblerScreen extends MachineScreenBase<AssemblerContainer> {
    private float rotation = 0.0F;
    private long lastFrame = 0L;

    public AssemblerScreen(AssemblerContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.assembler"));
        this.xSize = 208;
        this.ySize = 190;
        this.playerInventoryTitleY = this.ySize - 94;
    }

    /** Preview family currently selected on the server. */
    private WeaponFamily syncedFamily() {
        return TileAssembler.familyAt(
            this.container.getExtraFields().get(TileMachineBase.EXTRA_FIELD_OFFSET));
    }

    private MexMaterial syncedMaterial() {
        return TileAssembler.materialAt(
            this.container.getExtraFields().get(TileMachineBase.EXTRA_FIELD_OFFSET + 1));
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrices, int mouseX, int mouseY) {
        this.font.drawString(matrices, this.title.getString(), 8, 6, 0x404040);
        WeaponFamily family = syncedFamily();
        MexMaterial material = syncedMaterial();
        int quality = progress(4);
        WeaponStats stats = WeaponStats.compute(family, material,
            0.6F + 0.4F * (Math.max(1, Math.min(100, quality == 0 ? 20 : quality)) / 100.0F));
        int x = 116;
        int y = 30;
        this.font.drawString(matrices, family.getId().replace('_', ' ').toUpperCase(),
            x, y, 0x2B3A50);
        this.font.drawString(matrices, material.getId(),
            x, y + 10, 0x5A6A80);
        this.font.drawString(matrices, "DMG " + String.format("%.1f", stats.attackDamage), x, y + 24, 0x304050);
        this.font.drawString(matrices, "SPD " + String.format("%.2f", stats.attackSpeed), x, y + 34, 0x304050);
        this.font.drawString(matrices, "RCH " + String.format("%.2f", stats.reach), x, y + 44, 0x304050);
        this.font.drawString(matrices, "WGT " + String.format("%.2f", stats.weight), x, y + 54, 0x304050);
        this.font.drawString(matrices, "AP  " + String.format("%.0f%%", stats.armorPenetration * 100), x, y + 64, 0x304050);
        TextFormatting color = quality >= 90 ? TextFormatting.AQUA
            : quality >= 70 ? TextFormatting.GREEN : TextFormatting.YELLOW;
        this.font.drawString(matrices, "QLT " + quality, x, y + 74,
            color.getColor() == null ? 0xFFFFFF : color.getColor());
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.xSize) / 2;
        int top = (this.height - this.ySize) / 2;
        this.addButton(new net.minecraft.client.gui.widget.button.Button(left + 116, top + 118, 40, 16,
            new TranslationTextComponent("gui.mex.family"), b ->
                dev.almuddaththir.mex.net.MexClientActions.cycleFamily(this.container.getMachinePos(), 1)));
        this.addButton(new net.minecraft.client.gui.widget.button.Button(left + 158, top + 118, 40, 16,
            new TranslationTextComponent("gui.mex.material"), b ->
                dev.almuddaththir.mex.net.MexClientActions.cycleMaterial(this.container.getMachinePos(), 1)));
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        boolean animated = dev.almuddaththir.mex.MexConfig.CLIENT.animatedPreview.get();
        if (animated && lastFrame != 0L) {
            // The config throttle keeps low-end machines from re-orienting every frame.
            long elapsed = now - lastFrame;
            if (elapsed >= dev.almuddaththir.mex.MexConfig.CLIENT.previewRefreshTicks.get() * 16L) {
                rotation += Math.min(0.1F, elapsed / 1000.0F) * 55.0F;
            }
        }
        lastFrame = now;
        if (rotation > 360.0F) {
            rotation -= 360.0F;
        }
        super.render(matrices, mouseX, mouseY, partialTicks);

        int left = (this.width - this.xSize) / 2;
        int top = (this.height - this.ySize) / 2;
        // Real 3D rotating weapon preview in the stand's window.
        net.minecraft.client.gui.AbstractGui.fill(matrices, left + 46, top + 118, left + 110, top + 176, 0xFF202830);
        WeaponPreviewRenderer.drawRotatingItem(this, WeaponPreviewRenderer.resolveIcon(
                syncedFamily(), syncedMaterial()),
            left + 78, top + 146, 48.0F, rotation, 24.0F, partialTicks);
    }
}
