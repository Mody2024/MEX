package dev.almuddaththir.mex.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.client.render.WeaponPreviewRenderer;
import dev.almuddaththir.mex.container.AssemblerContainer;
import dev.almuddaththir.mex.machine.TileAssembler;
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

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrices, int mouseX, int mouseY) {
        this.font.drawString(matrices, this.title.getString(), 8, 6, 0x404040);
        TileAssembler machine = (TileAssembler) this.container.getMachine();
        if (machine == null) {
            return;
        }
        WeaponStats stats = machine.previewStats();
        int x = 116;
        int y = 30;
        this.font.drawString(matrices, machine.resolveFamily().getId().replace('_', ' ').toUpperCase(),
            x, y, 0x2B3A50);
        this.font.drawString(matrices, machine.resolveMaterial().getId(),
            x, y + 10, 0x5A6A80);
        this.font.drawString(matrices, "DMG " + String.format("%.1f", stats.attackDamage), x, y + 24, 0x304050);
        this.font.drawString(matrices, "SPD " + String.format("%.2f", stats.attackSpeed), x, y + 34, 0x304050);
        this.font.drawString(matrices, "RCH " + String.format("%.2f", stats.reach), x, y + 44, 0x304050);
        this.font.drawString(matrices, "WGT " + String.format("%.2f", stats.weight), x, y + 54, 0x304050);
        this.font.drawString(matrices, "AP  " + String.format("%.0f%%", stats.armorPenetration * 100), x, y + 64, 0x304050);
        int quality = machine.computeQuality();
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
        TileAssembler machine = this.container.getMachine() instanceof TileAssembler
            ? (TileAssembler) this.container.getMachine() : null;
        this.addButton(new net.minecraft.client.gui.widget.button.Button(left + 116, top + 118, 40, 16,
            new TranslationTextComponent("gui.mex.family"), b -> {
                if (machine != null) {
                    machine.cycleFamily(1);
                    dev.almuddaththir.mex.net.MexClientActions.cycleFamily(machine.getPos(), 1);
                }
            }));
        this.addButton(new net.minecraft.client.gui.widget.button.Button(left + 158, top + 118, 40, 16,
            new TranslationTextComponent("gui.mex.material"), b -> {
                if (machine != null) {
                    machine.cycleMaterial(1);
                    dev.almuddaththir.mex.net.MexClientActions.cycleMaterial(machine.getPos(), 1);
                }
            }));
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
        TileAssembler machine = this.container.getMachine() instanceof TileAssembler
            ? (TileAssembler) this.container.getMachine() : null;
        if (machine == null) {
            return;
        }
        // Real 3D rotating weapon preview in the stand's window.
        net.minecraft.client.gui.AbstractGui.fill(matrices, left + 46, top + 118, left + 110, top + 176, 0xFF202830);
        WeaponPreviewRenderer.drawRotatingItem(this, WeaponPreviewRenderer.resolveIcon(
                machine.resolveFamily(), machine.resolveMaterial()),
            left + 78, top + 146, 48.0F, rotation, 24.0F, partialTicks);
    }
}
