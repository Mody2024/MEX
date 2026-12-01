package dev.almuddaththir.mex.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.container.MachineContainerBase;
import dev.almuddaththir.mex.machine.MachineHeat;
import dev.almuddaththir.mex.machine.TileMachineBase;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Shared machine GUI: a real 176x166 panel drawn procedurally (no texture atlas
 * dependency), with slots, a progress arrow, a heat bar with band colouring and a
 * Forge Energy bar.
 *
 * <p>Every number rendered here comes from the container's synced int array, never
 * from the tile entity, because the client does not have one.</p>
 */
public abstract class MachineScreenBase<T extends MachineContainerBase> extends ContainerScreen<T> {
    private static final ResourceLocation BACKGROUND =
        new ResourceLocation("mex", "textures/gui/machine_base.png");
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 166;

    protected MachineScreenBase(T container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, title);
        this.xSize = PANEL_WIDTH;
        this.ySize = PANEL_HEIGHT;
        this.playerInventoryTitleY = this.ySize - 94;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrices, float partialTicks,
                                                   int mouseX, int mouseY) {
        int left = (this.width - this.xSize) / 2;
        int top = (this.height - this.ySize) / 2;
        // Panel
        fill(matrices, left, top, left + this.xSize, top + this.ySize, 0xFFC6C6C6);
        fill(matrices, left, top, left + this.xSize, top + 4, 0xFF8B8B8B);
        fill(matrices, left, top, left + 4, top + this.ySize, 0xFF8B8B8B);
        fill(matrices, left + this.xSize - 4, top, left + this.xSize, top + this.ySize, 0xFF565656);
        fill(matrices, left, top + this.ySize - 4, left + this.xSize, top + this.ySize, 0xFF565656);

        // Slot wells
        for (net.minecraft.inventory.container.Slot slot : this.container.inventorySlots) {
            int x = left + slot.xPos;
            int y = top + slot.yPos;
            fill(matrices, x - 1, y - 1, x + 17, y + 17, 0xFF8B8B8B);
            fill(matrices, x, y, x + 16, y + 16, 0xFF373737);
        }
        drawMachineOverlay(matrices, left, top, partialTicks);
    }

    /** Subclasses draw their progress arrows / gauges. */
    protected void drawMachineOverlay(MatrixStack matrices, int left, int top, float partialTicks) {
        int progress = field(TileMachineBase.F_PROGRESS);
        int total = Math.max(1, field(TileMachineBase.F_TOTAL));
        int filled = (int) (24.0F * progress / total);
        int arrowX = left + 78;
        int arrowY = top + 34;
        fill(matrices, arrowX, arrowY, arrowX + 24, arrowY + 12, 0xFF555555);
        fill(matrices, arrowX, arrowY, arrowX + filled, arrowY + 12, 0xFF3AD07A);

        int heat = field(TileMachineBase.F_HEAT);
        int maxHeat = Math.max(1, field(TileMachineBase.F_MAX_HEAT));
        int heatHeight = (int) (44.0F * heat / maxHeat);
        int barX = left + 152;
        int barY = top + 20;
        fill(matrices, barX, barY, barX + 8, barY + 44, 0xFF2B2B2B);
        int color = heatColor(heat, maxHeat);
        fill(matrices, barX + 1, barY + 43 - heatHeight, barX + 7, barY + 43, color);

        // Forge Energy buffer: only drawn when the machine actually has one.
        int maxEnergy = field(TileMachineBase.F_MAX_ENERGY);
        if (maxEnergy > 0) {
            int energy = field(TileMachineBase.F_ENERGY);
            int energyHeight = (int) (44.0F * energy / (float) maxEnergy);
            int ex = left + 8;
            int ey = top + 20;
            fill(matrices, ex, ey, ex + 8, ey + 44, 0xFF2B2B2B);
            fill(matrices, ex + 1, ey + 43 - energyHeight, ex + 7, ey + 43, 0xFFE0B030);
            fill(matrices, ex + 1, ey + 43 - Math.max(1, energyHeight), ex + 7, ey + 43, 0xFFFFE080);
        }
    }

    private int heatColor(int heat, int maxHeat) {
        MachineHeat model = new MachineHeat();
        model.setMaxHeat(maxHeat);
        model.addHeat(heat);
        switch (model.band()) {
            case MachineHeat.COLD: return 0xFF4A70C0;
            case MachineHeat.WARMING: return 0xFF4AC0C0;
            case MachineHeat.OPTIMAL: return 0xFF3AD07A;
            case MachineHeat.HOT: return 0xFFE0A030;
            case MachineHeat.OVERHEATED: return 0xFFE04030;
            default: return 0xFF999999;
        }
    }

    /** Synced machine data; identical on server and client. */
    protected int field(int index) {
        return this.container.field(index);
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrices);
        super.render(matrices, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrices, int mouseX, int mouseY) {
        this.font.drawString(matrices, this.title.getString(), 8, 6, 0x404040);
        int left = (this.width - this.xSize) / 2;
        int top = (this.height - this.ySize) / 2;
        int barX = left + 152;
        int barY = top + 20;
        if (mouseX >= barX && mouseX <= barX + 8 && mouseY >= barY && mouseY <= barY + 44) {
            MachineHeat model = new MachineHeat();
            model.setMaxHeat(Math.max(1, field(TileMachineBase.F_MAX_HEAT)));
            model.addHeat(field(TileMachineBase.F_HEAT));
            this.renderTooltip(matrices, new TranslationTextComponent(model.bandTranslationKey())
                .mergeStyle(TextFormatting.GOLD), mouseX, mouseY);
        }
        int ex = left + 8;
        int ey = top + 20;
        if (field(TileMachineBase.F_MAX_ENERGY) > 0 && mouseX >= ex && mouseX <= ex + 8
            && mouseY >= ey && mouseY <= ey + 44) {
            this.renderTooltip(matrices, new StringTextComponent(
                field(TileMachineBase.F_ENERGY) + " / "
                    + field(TileMachineBase.F_MAX_ENERGY) + " FE")
                .mergeStyle(TextFormatting.YELLOW), mouseX, mouseY);
        }
    }

    @Override
    protected void init() {
        super.init();
        this.titleX = 8;
    }
}
